package com.habitflow.backend.habit.dto;

import java.time.LocalDate;
import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

public record HabitDto(@NotBlank String id, @NotBlank String planId, @NotNull LocalDate createdAt,
        LocalDate archivedAt, @NotNull @Valid ScheduleDto schedule,
        @NotEmpty List<@NotNull @Valid HabitDefinitionVersionDto> versions) {
}
