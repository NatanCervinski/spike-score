package com.spikescore.controller;

import com.spikescore.dto.CreateMatchRequest;
import com.spikescore.dto.CreateMatchResponse;
import com.spikescore.dto.MatchListItem;
import com.spikescore.dto.MatchStateResponse;
import com.spikescore.service.MatchService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/matches")
public class MatchController {

    private final MatchService matchService;

    public MatchController(MatchService matchService) {
        this.matchService = matchService;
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
}
