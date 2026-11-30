package com.spikescore.service;

import com.spikescore.dto.*;
import com.spikescore.model.Match;
import com.spikescore.model.MatchEvent;
import com.spikescore.model.MatchState;
import com.spikescore.repository.MatchEventRepository;
import com.spikescore.repository.MatchRepository;
import com.spikescore.repository.MatchStateRepository;
import com.spikescore.scoring.RulesSnapshotCodec;
import com.spikescore.scoring.ScoringRulesProvider;
import com.spikescore.scoring.SetScoreHistory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Set;

@Service
public class MatchService {

    private static final Set<String> ACTIVE_STATUSES = Set.of("CREATED", "LIVE");
    private static final Set<Integer> VALID_FORMATS = Set.of(3, 5);

    private final MatchRepository matchRepository;
    private final MatchStateRepository stateRepository;
    private final MatchEventRepository eventRepository;
    private final SpectatorCodeGenerator codeGenerator;
    private final AdminPinGenerator pinGenerator;
    private final PinHasher pinHasher;
    private final ScoringRulesProvider rulesProvider;
    private final RulesSnapshotCodec rulesCodec;
    private final SetScoreHistory setScoreHistory;
    private final ApplicationEventPublisher eventPublisher;

    public MatchService(MatchRepository matchRepository,
                        MatchStateRepository stateRepository,
                        MatchEventRepository eventRepository,
                        SpectatorCodeGenerator codeGenerator,
                        AdminPinGenerator pinGenerator,
                        PinHasher pinHasher,
                        ScoringRulesProvider rulesProvider,
                        RulesSnapshotCodec rulesCodec,
                        SetScoreHistory setScoreHistory,
                        ApplicationEventPublisher eventPublisher) {
        this.matchRepository = matchRepository;
        this.stateRepository = stateRepository;
        this.eventRepository = eventRepository;
        this.codeGenerator = codeGenerator;
        this.pinGenerator = pinGenerator;
        this.pinHasher = pinHasher;
        this.rulesProvider = rulesProvider;
        this.rulesCodec = rulesCodec;
        this.setScoreHistory = setScoreHistory;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public CreateMatchResponse createMatch(CreateMatchRequest request) {
        if (!VALID_FORMATS.contains(request.matchFormat())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "matchFormat deve ser 3 ou 5");
        }

        String adminPin = pinGenerator.generate();
        String spectatorCode = codeGenerator.generateUnique(
                matchRepository::existsBySpectatorCode);

        Match match = new Match(
                request.teamAName(),
                request.teamBName(),
                request.matchFormat().shortValue(),
                pinHasher.hash(adminPin),
                spectatorCode);
        // regras congeladas: a partida inteira joga com os parâmetros vigentes
        // no momento da criação, mesmo que o regulamento mude depois
        match.setRulesSnapshot(rulesCodec.serialize(
                rulesProvider.currentRules(request.matchFormat()),
                ScoringRulesProvider.CURRENT_VERSION));
        matchRepository.save(match);

        stateRepository.save(new MatchState(match.getId()));

        return new CreateMatchResponse(match.getId(), spectatorCode, adminPin);
    }

    @Transactional(readOnly = true)
    public List<MatchListItem> listActiveMatches() {
        return matchRepository.findByStatusInOrderByCreatedAtDesc(ACTIVE_STATUSES)
                .stream()
                .map(MatchListItem::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public MatchStateResponse openControlSession(ControlSessionRequest request) {
        Match match = matchRepository.findBySpectatorCode(request.spectatorCode())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Partida não encontrada"));
        validatePin(match, request.adminPin());
        return responseFrom(match, findState(match.getId()));
    }

    @Transactional(readOnly = true)
    public MatchStateResponse getMatchState(Long matchId, String pin) {
        Match match = findMatch(matchId);
        validatePin(match, pin);
        return responseFrom(match, findState(matchId));
    }

    @Transactional(readOnly = true)
    public MatchStateResponse getMatchBySpectatorCode(String spectatorCode) {
        Match match = matchRepository.findBySpectatorCode(spectatorCode)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Partida não encontrada"));
        return responseFrom(match, findState(match.getId()));
    }

    @Transactional
    public MatchStateResponse startMatch(Long matchId, String pin) {
        Match match = findMatch(matchId);
        validatePin(match, pin);

        if (!"CREATED".equals(match.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Partida não está no status CREATED");
        }

        match.setStatus("LIVE");
        matchRepository.save(match);

        MatchState state = findState(matchId);
        state.setServingTeam("A");
        stateRepository.save(state);
        // âncora do replay: sem este evento, desfazer o primeiro ponto
        // perderia o sacador inicial (estado derivado precisa de evento)
        eventRepository.save(new MatchEvent(matchId, "INITIAL_SERVE_A", null, (short) 1));

        MatchStateResponse response = responseFrom(match, state);
        eventPublisher.publishEvent(new MatchStateChanged(match.getSpectatorCode(), response));
        return response;
    }

    private MatchStateResponse responseFrom(Match match, MatchState state) {
        return MatchStateResponse.from(match, state, setScoreHistory.read(state));
    }

    private Match findMatch(Long matchId) {
        return matchRepository.findById(matchId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Partida não encontrada"));
    }

    private MatchState findState(Long matchId) {
        return stateRepository.findById(matchId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Estado da partida não encontrado"));
    }

    private void validatePin(Match match, String pin) {
        if (pin == null || pin.isBlank()
                || !pinHasher.hash(pin).equals(match.getPinHash())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "PIN inválido");
        }
    }
}
