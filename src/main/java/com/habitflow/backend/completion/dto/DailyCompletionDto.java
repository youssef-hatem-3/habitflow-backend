package com.habitflow.backend.completion.dto;

import java.time.Instant;
import java.time.LocalDate;

public record DailyCompletionDto(String habitId, LocalDate date, Instant completedAt) {
}
