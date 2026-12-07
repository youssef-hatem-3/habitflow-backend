package com.habitflow.backend.completion.dto;

import java.time.Instant;
import jakarta.validation.constraints.NotNull;

public record SaveCompletionRequest(@NotNull Instant completedAt) {
}
