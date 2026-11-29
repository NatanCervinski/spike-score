package com.spikescore.dto;

import com.spikescore.model.Match;

import java.time.Instant;

public record MatchListItem(
        Long id,
        String teamAName,
        String teamBName,
        String status,
        Instant createdAt
) {
    public static MatchListItem from(Match match) {
        return new MatchListItem(
                match.getId(),
                match.getTeamAName(),
                match.getTeamBName(),
                match.getStatus(),
                match.getCreatedAt()
        );
    }
}
