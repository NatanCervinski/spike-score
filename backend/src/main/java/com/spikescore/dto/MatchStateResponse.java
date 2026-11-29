package com.spikescore.dto;

import com.spikescore.model.Match;
import com.spikescore.model.MatchState;

public record MatchStateResponse(
        Long id,
        String teamAName,
        String teamBName,
        int matchFormat,
        String status,
        int currentSet,
        int scoreA,
        int scoreB,
        int setsWonA,
        int setsWonB,
        int timeoutsA,
        int timeoutsB,
        String servingTeam
) {
    public static MatchStateResponse from(Match match, MatchState state) {
        return new MatchStateResponse(
                match.getId(),
                match.getTeamAName(),
                match.getTeamBName(),
                match.getMatchFormat(),
                match.getStatus(),
                state.getCurrentSet(),
                state.getScoreA(),
                state.getScoreB(),
                state.getSetsWonA(),
                state.getSetsWonB(),
                state.getTimeoutsA(),
                state.getTimeoutsB(),
                state.getServingTeam()
        );
    }
}
