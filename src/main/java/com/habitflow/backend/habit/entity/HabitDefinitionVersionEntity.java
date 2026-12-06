package com.habitflow.backend.habit.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import com.habitflow.backend.habit.entity.HabitEntity;

@Entity
@Table(name = "habit_definition_versions", schema = "public")
public class HabitDefinitionVersionEntity {
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "text", updatable = false)
    private String id;

    @Column(name = "name", nullable = false, columnDefinition = "text")
    private String name;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(name = "effective_to", nullable = true)
    private LocalDate effectiveTo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "habit_id", nullable = false, updatable = false)
    private HabitEntity habit;

    protected HabitDefinitionVersionEntity() {}

    public HabitDefinitionVersionEntity(String id, String name, LocalDate effectiveFrom, LocalDate effectiveTo, HabitEntity habit) {
        this.id = id;
        this.name = name;
        this.effectiveFrom = effectiveFrom;
        this.effectiveTo = effectiveTo;
        this.habit = habit;
    }

    public String getId() { return id; }

    public String getName() { return name; }

    public LocalDate getEffectiveFrom() { return effectiveFrom; }

    public LocalDate getEffectiveTo() { return effectiveTo; }

    public HabitEntity getHabit() { return habit; }
}
