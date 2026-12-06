package com.habitflow.backend.plan.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import com.habitflow.backend.user.entity.UserEntity;

@Entity
@Table(name = "monthly_plans", schema = "public")
public class MonthlyPlanEntity {
    @Id
    @Column(name = "id", nullable = false, columnDefinition = "text", updatable = false)
    private String id;

    @Column(name = "year", nullable = false)
    private Integer year;

    @Column(name = "month", nullable = false)
    private Short month;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, updatable = false)
    private UserEntity user;

    protected MonthlyPlanEntity() {}

    public MonthlyPlanEntity(String id, Integer year, Short month, UserEntity user) {
        this.id = id;
        this.year = year;
        this.month = month;
        this.user = user;
    }

    public String getId() { return id; }

    public Integer getYear() { return year; }

    public Short getMonth() { return month; }

    public UserEntity getUser() { return user; }
}
