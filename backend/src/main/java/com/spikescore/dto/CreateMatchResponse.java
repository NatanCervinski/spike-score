package com.spikescore.dto;

public record CreateMatchResponse(
        Long id,
        String spectatorCode,
        String adminPin
) {}
