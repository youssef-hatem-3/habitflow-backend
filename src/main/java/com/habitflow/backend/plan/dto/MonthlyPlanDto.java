package com.habitflow.backend.plan.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record MonthlyPlanDto(@NotBlank String id, @Min(1) @Max(9999) int year,
        @Min(1) @Max(12) int month) {
}
