package com.habitflow.backend.completion.entity;

import com.habitflow.backend.habit.entity.HabitEntity;
import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "daily_completions", schema = "public")
public class DailyCompletionEntity {
    @EmbeddedId
    private DailyCompletionId id;
    @MapsId("habitId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "habit_id", nullable = false, updatable = false)
    private HabitEntity habit;
    @Column(name = "completed_at", nullable = false, updatable = false)
    private Instant completedAt;

    protected DailyCompletionEntity() {}
    public DailyCompletionEntity(HabitEntity habit, LocalDate date, Instant completedAt) {
        this.habit = java.util.Objects.requireNonNull(habit);
        this.id = new DailyCompletionId(habit.getId(), date);
        this.completedAt = java.util.Objects.requireNonNull(completedAt);
    }
    public DailyCompletionId getId() { return id; }
    public HabitEntity getHabit() { return habit; }
    public Instant getCompletedAt() { return completedAt; }
}
