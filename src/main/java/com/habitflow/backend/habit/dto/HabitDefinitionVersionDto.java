package com.habitflow.backend.habit.dto;

import java.time.LocalDate;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record HabitDefinitionVersionDto(@NotBlank String id, @NotBlank String name,
        @NotNull LocalDate effectiveFrom, LocalDate effectiveTo) {
}
