package com.spikescore.service;

import com.spikescore.dto.MatchStateResponse;
import com.spikescore.model.Match;
import com.spikescore.model.MatchEvent;
import com.spikescore.model.MatchState;
import com.spikescore.repository.MatchEventRepository;
import com.spikescore.repository.MatchRepository;
import com.spikescore.repository.MatchStateRepository;
import com.spikescore.scoring.MatchEventType;
import com.spikescore.scoring.MatchStateProjector;
import com.spikescore.scoring.RulesSnapshotCodec;
import com.spikescore.scoring.ScoringEngine;
import com.spikescore.scoring.ScoringRules;
import com.spikescore.scoring.ScoringRulesProvider;
import com.spikescore.scoring.SetScoreHistory;
import com.spikescore.scoring.Team;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

/**
 * Pontuação da partida: decide eventos via {@link ScoringEngine} (com as
 * regras congeladas da partida), persiste o log e re-deriva o estado por
 * replay — a única fonte da lógica de transição é a engine.
 */
@Service
public class MatchScoringService {

    private final MatchRepository matchRepository;
    private final MatchStateRepository stateRepository;
    private final MatchEventRepository eventRepository;
    private final ScoringEngine engine;
    private final MatchStateProjector projector;
    private final ScoringRulesProvider rulesProvider;
    private final RulesSnapshotCodec rulesCodec;
    private final SetScoreHistory setScoreHistory;
    private final PinHasher pinHasher;
    private final ApplicationEventPublisher eventPublisher;

    public MatchScoringService(MatchRepository matchRepository,
                               MatchStateRepository stateRepository,
                               MatchEventRepository eventRepository,
                               ScoringEngine engine,
                               MatchStateProjector projector,
                               ScoringRulesProvider rulesProvider,
                               RulesSnapshotCodec rulesCodec,
                               SetScoreHistory setScoreHistory,
                               PinHasher pinHasher,
                               ApplicationEventPublisher eventPublisher) {
        this.matchRepository = matchRepository;
        this.stateRepository = stateRepository;
        this.eventRepository = eventRepository;
        this.engine = engine;
        this.projector = projector;
        this.rulesProvider = rulesProvider;
        this.rulesCodec = rulesCodec;
        this.setScoreHistory = setScoreHistory;
        this.pinHasher = pinHasher;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public MatchStateResponse scorePoint(Long matchId, String pin, Team team) {
        Match match = findAndValidate(matchId, pin);
        requireLive(match);
        MatchState state = lockState(matchId);
        ScoringRules rules = rulesOf(match);

        List<MatchEventType.Generated> generated = engine.onPoint(state, team, rules);
        persist(matchId, generated);
        MatchStateResponse response = refresh(match, rules);
        eventPublisher.publishEvent(new MatchStateChanged(match.getSpectatorCode(), response));
        return response;
    }

    @Transactional
    public MatchStateResponse callTimeout(Long matchId, String pin, Team team) {
        Match match = findAndValidate(matchId, pin);
        requireLive(match);
        MatchState state = lockState(matchId);
        ScoringRules rules = rulesOf(match);

        if (!engine.canCallTimeout(state, team, rules)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cota de timeouts esgotada no set atual");
        }
        persist(matchId, List.of(engine.onTimeout(state, team, rules)));
        MatchStateResponse response = refresh(match, rules);
        eventPublisher.publishEvent(new MatchStateChanged(match.getSpectatorCode(), response));
        return response;
    }

    @Transactional
    public MatchStateResponse undoLast(Long matchId, String pin) {
        Match match = findAndValidate(matchId, pin);
        if ("CREATED".equals(match.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Partida não iniciada");
        }

        // mais recentes primeiro: o lote da última ação vai do índice 0
        // até o último POINT_/TIMEOUT_ encontrado (inclusive)
        List<MatchEvent> active = eventRepository
                .findByMatchIdAndUndoneOrderByCreatedAtDescIdDesc(matchId, false);
        int batchEnd = -1;
        for (int i = 0; i < active.size(); i++) {
            String type = active.get(i).getEventType();
            if (type.startsWith("POINT_") || type.startsWith("TIMEOUT_")) {
                batchEnd = i;
                break;
            }
        }
        if (batchEnd == -1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Nada a desfazer");
        }
        for (int i = 0; i <= batchEnd; i++) {
            active.get(i).setUndone(true);
        }
        eventRepository.saveAll(active.subList(0, batchEnd + 1));

        ScoringRules rules = rulesOf(match);
        MatchStateResponse response = refresh(match, rules);

        if ("FINISHED".equals(match.getStatus()) && !hasActiveMatchEnd(matchId)) {
            match.setStatus("LIVE");
            match.setFinishedAt(null);
            matchRepository.save(match);
            MatchState fresh = projectActive(matchId, rules);
            response = MatchStateResponse.from(match, fresh, setScoreHistory.read(fresh));
        }
        eventPublisher.publishEvent(new MatchStateChanged(match.getSpectatorCode(), response));
        return response;
    }

    // ---------- mecânica comum ----------

    /** Persiste o lote de eventos gerado por uma ação. */
    private void persist(Long matchId, List<MatchEventType.Generated> generated) {
        List<MatchEvent> entities = generated.stream()
                .map(g -> new MatchEvent(matchId, g.type().code(), null, g.setNumber()))
                .toList();
        eventRepository.saveAll(entities);
    }

    /** Re-deriva o estado do log ativo, persiste e sincroniza o status do aggregate. */
    private MatchStateResponse refresh(Match match, ScoringRules rules) {
        MatchState state = projectActive(match.getId(), rules);
        stateRepository.save(state);

        boolean ended = hasActiveMatchEnd(match.getId());
        if (ended && !"FINISHED".equals(match.getStatus())) {
            match.setStatus("FINISHED");
            match.setFinishedAt(Instant.now());
            matchRepository.save(match);
        }
        return MatchStateResponse.from(match, state, setScoreHistory.read(state));
    }

    private boolean hasActiveMatchEnd(Long matchId) {
        return eventRepository.findByMatchIdOrderByCreatedAtAscIdAsc(matchId).stream()
                .anyMatch(e -> !e.isUndone() && "MATCH_END".equals(e.getEventType()));
    }

    private MatchState projectActive(Long matchId, ScoringRules rules) {
        List<MatchEvent> active = eventRepository.findByMatchIdOrderByCreatedAtAscIdAsc(matchId)
                .stream().filter(e -> !e.isUndone()).toList();
        return projector.project(matchId, active, rules);
    }

    /** Regras congeladas da partida; partidas antigas sem snapshot usam as vigentes. */
    private ScoringRules rulesOf(Match match) {
        String snapshot = match.getRulesSnapshot();
        return snapshot != null
                ? rulesCodec.deserialize(snapshot)
                : rulesProvider.currentRules(match.getMatchFormat());
    }

    private Match findAndValidate(Long matchId, String pin) {
        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Partida não encontrada"));
        if (pin == null || pin.isBlank() || !pinHasher.hash(pin).equals(match.getPinHash())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "PIN inválido");
        }
        return match;
    }

    private MatchState lockState(Long matchId) {
        return stateRepository.lockByMatchId(matchId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Estado da partida não encontrado"));
    }

    private void requireLive(Match match) {
        if (!"LIVE".equals(match.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Partida não está ao vivo");
        }
    }
}
