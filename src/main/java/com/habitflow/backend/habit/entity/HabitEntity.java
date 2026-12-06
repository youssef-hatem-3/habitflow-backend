package com.habitflow.backend.habit.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import com.habitflow.backend.plan.entity.MonthlyPlanEntity;

@Entity
@Table(name = "habits", schema = "public")
public class HabitEntity {
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "text", updatable = false)
    private String id;

    @Column(name = "created_at", nullable = false)
    private LocalDate createdAt;

    @Column(name = "archived_at", nullable = true)
    private LocalDate archivedAt;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "plan_id", nullable = false, updatable = false)
    private MonthlyPlanEntity plan;

    protected HabitEntity() {}

    public HabitEntity(String id, LocalDate createdAt, LocalDate archivedAt, MonthlyPlanEntity plan) {
        this.id = id;
        this.createdAt = createdAt;
        this.archivedAt = archivedAt;
        this.plan = plan;
    }

    public String getId() { return id; }

    public LocalDate getCreatedAt() { return createdAt; }

    public LocalDate getArchivedAt() { return archivedAt; }

    public MonthlyPlanEntity getPlan() { return plan; }

    public void archiveOn(LocalDate date) { this.archivedAt = java.util.Objects.requireNonNull(date); }
}
