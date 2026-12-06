package com.habitflow.backend.habit.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import com.habitflow.backend.habit.entity.HabitEntity;

@Entity
@Table(name = "schedules", schema = "public")
public class ScheduleEntity {
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "text", updatable = false)
    private String id;

    @Column(name = "recurrence", nullable = false, columnDefinition = "text")
    private String recurrence;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "habit_id", nullable = false, updatable = false, unique = true)
    private HabitEntity habit;

    protected ScheduleEntity() {}

    public ScheduleEntity(String id, String recurrence, LocalDate startDate, LocalDate endDate, HabitEntity habit) {
        this.id = id;
        this.recurrence = recurrence;
        this.startDate = startDate;
        this.endDate = endDate;
        this.habit = habit;
    }

    public String getId() { return id; }

    public String getRecurrence() { return recurrence; }

    public LocalDate getStartDate() { return startDate; }

    public LocalDate getEndDate() { return endDate; }

    public HabitEntity getHabit() { return habit; }
}
