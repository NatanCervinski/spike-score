package com.spikescore.controller;

import com.spikescore.dto.ControlSessionRequest;
import com.spikescore.dto.CreateMatchRequest;
import com.spikescore.dto.CreateMatchResponse;
import com.spikescore.dto.MatchListItem;
import com.spikescore.dto.MatchStateResponse;
import com.spikescore.dto.TeamRequest;
import com.spikescore.service.MatchScoringService;
import com.spikescore.service.MatchService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/matches")
public class MatchController {

    private final MatchService matchService;
    private final MatchScoringService scoringService;

    public MatchController(MatchService matchService, MatchScoringService scoringService) {
        this.matchService = matchService;
        this.scoringService = scoringService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CreateMatchResponse createMatch(@Valid @RequestBody CreateMatchRequest request) {
        return matchService.createMatch(request);
    }

    @GetMapping
    public List<MatchListItem> listMatches() {
        return matchService.listActiveMatches();
    }

    @PostMapping("/control-session")
    public MatchStateResponse openControlSession(@Valid @RequestBody ControlSessionRequest request) {
        return matchService.openControlSession(request);
    }

    @GetMapping("/{id}")
    public MatchStateResponse getMatch(@PathVariable Long id,
                                       @RequestHeader(value = "X-Match-Pin", required = false) String pin) {
        return matchService.getMatchState(id, pin);
    }

    @GetMapping("/watch/{spectatorCode}")
    public MatchStateResponse watchMatch(@PathVariable String spectatorCode) {
        return matchService.getMatchBySpectatorCode(spectatorCode);
    }

    @PostMapping("/{id}/start")
    public MatchStateResponse startMatch(@PathVariable Long id,
                                         @RequestHeader(value = "X-Match-Pin", required = false) String pin) {
        return matchService.startMatch(id, pin);
    }

    @PostMapping("/{id}/score")
    public MatchStateResponse scorePoint(@PathVariable Long id,
                                         @RequestHeader(value = "X-Match-Pin", required = false) String pin,
                                         @Valid @RequestBody TeamRequest request) {
        return scoringService.scorePoint(id, pin, request.team());
    }

    @PostMapping("/{id}/timeout")
    public MatchStateResponse callTimeout(@PathVariable Long id,
                                          @RequestHeader(value = "X-Match-Pin", required = false) String pin,
                                          @Valid @RequestBody TeamRequest request) {
        return scoringService.callTimeout(id, pin, request.team());
    }

    @PostMapping("/{id}/undo")
    public MatchStateResponse undo(@PathVariable Long id,
                                   @RequestHeader(value = "X-Match-Pin", required = false) String pin) {
        return scoringService.undoLast(id, pin);
    }
}
