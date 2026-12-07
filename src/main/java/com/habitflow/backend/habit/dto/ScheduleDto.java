package com.habitflow.backend.habit.dto;

import java.time.LocalDate;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record ScheduleDto(@NotBlank String id, @NotNull @Pattern(regexp = "daily") String recurrence,
        @NotNull LocalDate startDate, @NotNull LocalDate endDate) {
}
