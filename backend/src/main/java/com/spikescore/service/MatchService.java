package com.spikescore.service;

import com.spikescore.dto.*;
import com.spikescore.model.Match;
import com.spikescore.model.MatchState;
import com.spikescore.repository.MatchRepository;
import com.spikescore.repository.MatchStateRepository;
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
    private final SpectatorCodeGenerator codeGenerator;
    private final AdminPinGenerator pinGenerator;
    private final PinHasher pinHasher;

    public MatchService(MatchRepository matchRepository,
                        MatchStateRepository stateRepository,
                        SpectatorCodeGenerator codeGenerator,
                        AdminPinGenerator pinGenerator,
                        PinHasher pinHasher) {
        this.matchRepository = matchRepository;
        this.stateRepository = stateRepository;
        this.codeGenerator = codeGenerator;
        this.pinGenerator = pinGenerator;
        this.pinHasher = pinHasher;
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
    public MatchStateResponse getMatchState(Long matchId, String pin) {
        Match match = findMatch(matchId);
        validatePin(match, pin);
        return MatchStateResponse.from(match, findState(matchId));
    }

    @Transactional(readOnly = true)
    public MatchStateResponse getMatchBySpectatorCode(String spectatorCode) {
        Match match = matchRepository.findBySpectatorCode(spectatorCode)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Partida não encontrada"));
        return MatchStateResponse.from(match, findState(match.getId()));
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
        state.setServingTeam("A"); // time A saca primeiro
        stateRepository.save(state);

        return MatchStateResponse.from(match, state);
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
