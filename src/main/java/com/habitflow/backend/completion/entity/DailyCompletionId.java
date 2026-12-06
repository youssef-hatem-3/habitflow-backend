package com.habitflow.backend.completion.entity;

import jakarta.persistence.*;
import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;

@Embeddable
public class DailyCompletionId implements Serializable {
    private static final long serialVersionUID = 1L;
    @Column(name = "habit_id", nullable = false, columnDefinition = "text", updatable = false)
    private String habitId;
    @Column(name = "completion_date", nullable = false, updatable = false)
    private LocalDate completionDate;

    protected DailyCompletionId() {}
    public DailyCompletionId(String habitId, LocalDate completionDate) {
        this.habitId = Objects.requireNonNull(habitId);
        this.completionDate = Objects.requireNonNull(completionDate);
    }
    public String getHabitId() { return habitId; }
    public LocalDate getCompletionDate() { return completionDate; }
    @Override public boolean equals(Object other) {
        return this == other || other instanceof DailyCompletionId that
                && Objects.equals(habitId, that.habitId) && Objects.equals(completionDate, that.completionDate);
    }
    @Override public int hashCode() { return Objects.hash(habitId, completionDate); }
}
