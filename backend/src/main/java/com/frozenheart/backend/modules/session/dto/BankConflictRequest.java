package com.frozenheart.backend.modules.session.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record BankConflictRequest(
        @NotNull Action action,
        @NotBlank @Size(max = 500) String reason) {
    public enum Action { WITHDRAW, REQUEST_REVIEW }
}
