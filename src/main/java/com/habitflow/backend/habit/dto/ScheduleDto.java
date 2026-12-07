package com.habitflow.backend.habit.dto;

import java.time.LocalDate;

public record ScheduleDto(String id, String recurrence, LocalDate startDate, LocalDate endDate) {
}
