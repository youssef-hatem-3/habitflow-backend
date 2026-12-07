package com.habitflow.backend.habit.dto;

import java.time.LocalDate;

public record HabitDefinitionVersionDto(String id, String name, LocalDate effectiveFrom, LocalDate effectiveTo) {
}
