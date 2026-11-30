package com.spikescore.dto;

import jakarta.validation.constraints.NotBlank;

public record ControlSessionRequest(

        @NotBlank
        String spectatorCode,

        @NotBlank
        String adminPin
) {}
