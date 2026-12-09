package com.habitflow.backend.user.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "users", schema = "public")
public class UserEntity {
    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "auth_subject", nullable = false, columnDefinition = "text")
    private String authSubject;

    @Column(name = "onboarding_completed", nullable = false)
    private boolean onboardingCompleted;

    @org.hibernate.annotations.Generated(event = org.hibernate.generator.EventType.INSERT)
    @Column(name = "created_at", nullable = false, updatable = false, insertable = false)
    private Instant createdAt;

    protected UserEntity() {}

    public UserEntity(UUID id, String authSubject) {
        this.id = id;
        this.authSubject = authSubject;
    }

    public UUID getId() { return id; }

    public String getAuthSubject() { return authSubject; }

    public boolean isOnboardingCompleted() { return onboardingCompleted; }

    public void completeOnboarding() {
        if (!onboardingCompleted) {
            onboardingCompleted = true;
        }
    }

    public Instant getCreatedAt() { return createdAt; }
}
