package com.habitflow.backend;

import com.habitflow.backend.completion.dto.SaveCompletionRequest;
import com.habitflow.backend.habit.dto.HabitDefinitionVersionDto;
import com.habitflow.backend.habit.dto.HabitDto;
import com.habitflow.backend.habit.dto.ScheduleDto;
import com.habitflow.backend.plan.dto.MonthlyPlanDto;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class ApiDtoValidationTests {

    private static final LocalDate START = LocalDate.parse("2026-11-01");
    private static final LocalDate END = LocalDate.parse("2026-11-30");

    @Test
    void acceptsValidPlanHabitAndCompletionRequest() {
        assertThat(violations(new MonthlyPlanDto("plan-1", 2026, 11))).isEmpty();
        assertThat(violations(validHabit())).isEmpty();
        assertThat(violations(new SaveCompletionRequest(java.time.Instant.parse("2026-11-15T22:30:00Z"))))
                .isEmpty();
    }

    @Test
    void rejectsMissingAndOutOfRangePlanFields() {
        assertThat(violations(new MonthlyPlanDto(" ", 0, 13)))
                .containsExactlyInAnyOrder("id", "year", "month");
    }

    @Test
    void cascadesIntoScheduleAndVersions() {
        var habit = new HabitDto("habit-1", "plan-1", START, null,
                new ScheduleDto(" ", "weekly", null, END),
                List.of(new HabitDefinitionVersionDto("version-1", " ", null, null)));
        assertThat(violations(habit)).contains("schedule.id", "schedule.recurrence",
                "schedule.startDate", "versions[0].name", "versions[0].effectiveFrom");
        assertThat(violations(new HabitDto("habit-1", "plan-1", START, null,
                validHabit().schedule(), List.of()))).contains("versions");
    }

    @Test
    void rejectsMissingCompletionTimestamp() {
        assertThat(violations(new SaveCompletionRequest(null))).containsExactly("completedAt");
    }

    private static HabitDto validHabit() {
        return new HabitDto("habit-1", "plan-1", START, null,
                new ScheduleDto("schedule-1", "daily", START, END),
                List.of(new HabitDefinitionVersionDto("version-1", "Read", START, null)));
    }

    private static Set<String> violations(Object value) {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            return factory.getValidator().validate(value).stream()
                    .map(violation -> violation.getPropertyPath().toString())
                    .collect(Collectors.toSet());
        }
    }
}
