package com.frozenheart.backend.modules.gamification.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReviewErrorRequest(
        @NotBlank @Size(max = 100) String reportKey,
        @NotNull Boolean confirmed,
        @Size(max = 500) String notes
) {}
