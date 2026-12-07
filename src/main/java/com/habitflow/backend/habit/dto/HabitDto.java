package com.habitflow.backend.habit.dto;

import java.time.LocalDate;
import java.util.List;

public record HabitDto(String id, String planId, LocalDate createdAt, LocalDate archivedAt,
        ScheduleDto schedule, List<HabitDefinitionVersionDto> versions) {
}
