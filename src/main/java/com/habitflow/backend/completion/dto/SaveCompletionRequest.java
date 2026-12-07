package com.habitflow.backend.completion.dto;

import java.time.Instant;

public record SaveCompletionRequest(Instant completedAt) {
}
