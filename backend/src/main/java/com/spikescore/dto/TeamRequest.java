package com.spikescore.dto;

import jakarta.validation.constraints.NotNull;
import com.spikescore.scoring.Team;

public record TeamRequest(@NotNull Team team) {}
