package com.habitflow.backend;

import com.habitflow.backend.completion.dto.DailyCompletionDto;
import com.habitflow.backend.completion.dto.SaveCompletionRequest;
import com.habitflow.backend.habit.dto.HabitDefinitionVersionDto;
import com.habitflow.backend.habit.dto.HabitDto;
import com.habitflow.backend.habit.dto.ScheduleDto;
import com.habitflow.backend.plan.dto.MonthlyPlanDto;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ApiDtoSerializationTests {

    private final JsonMapper mapper = JsonMapper.builder().findAndAddModules().build();

    @Test
    void serializesPlanAndNestedHabitWithLocalDates() {
        var plan = new MonthlyPlanDto("plan-2026-nov", 2026, 11);
        var habit = new HabitDto("habit-reading", plan.id(), LocalDate.parse("2026-11-01"), null,
                new ScheduleDto("schedule-reading", "daily", LocalDate.parse("2026-11-01"),
                        LocalDate.parse("2026-11-30")),
                List.of(new HabitDefinitionVersionDto("version-1", "Read 10 pages",
                        LocalDate.parse("2026-11-01"), null)));

        var planJson = mapper.readTree(mapper.writeValueAsString(plan));
        var habitJson = mapper.readTree(mapper.writeValueAsString(habit));

        assertThat(planJson.get("month").intValue()).isEqualTo(11);
        assertThat(habitJson.get("createdAt").asText()).isEqualTo("2026-11-01");
        assertThat(habitJson.get("schedule").get("recurrence").asText()).isEqualTo("daily");
        assertThat(habitJson.get("versions").get(0).get("effectiveTo").isNull()).isTrue();
        assertThat(mapper.readValue(mapper.writeValueAsString(habit), HabitDto.class)).isEqualTo(habit);
    }

    @Test
    void keepsCompletionDateIndependentOfUtcTimestamp() {
        var completion = new DailyCompletionDto("habit-reading", LocalDate.parse("2026-11-16"),
                Instant.parse("2026-11-15T22:30:00Z"));
        var json = mapper.readTree(mapper.writeValueAsString(completion));

        assertThat(json.get("date").asText()).isEqualTo("2026-11-16");
        assertThat(json.get("completedAt").asText()).isEqualTo("2026-11-15T22:30:00Z");
        assertThat(mapper.readValue(mapper.writeValueAsString(completion), DailyCompletionDto.class))
                .isEqualTo(completion);
        assertThat(mapper.readValue("{\"completedAt\":\"2026-11-15T22:30:00Z\"}",
                SaveCompletionRequest.class).completedAt()).isEqualTo(completion.completedAt());
    }
}
