package com.spikescore.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateMatchRequest(

        @NotBlank
        @Size(max = 100)
        String teamAName,

        @NotBlank
        @Size(max = 100)
        String teamBName,

        @NotNull
        Integer matchFormat // 3 ou 5
) {}
