package com.habitflow.backend.onboarding;

import com.habitflow.backend.plan.entity.MonthlyPlanEntity;
import com.habitflow.backend.plan.repository.MonthlyPlanRepository;
import com.habitflow.backend.user.entity.UserEntity;
import com.habitflow.backend.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

@Testcontainers
class EntryStatePersistenceIT {
    @Container
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17");

    @SpringBootConfiguration
    @EnableAutoConfiguration
    @EntityScan("com.habitflow.backend")
    @EnableJpaRepositories("com.habitflow.backend")
    @Import(EntryStateService.class)
    static class PersistenceApplication {
        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-01-31T23:59:59Z"), ZoneOffset.UTC);
        }
    }

    @Test
    void readsThreeLaunchStatesAndScopesCurrentUtcMonthToUser() {
        try (var context = new SpringApplicationBuilder(PersistenceApplication.class).run(
                "--spring.main.web-application-type=none",
                "--spring.datasource.url=" + postgres.getJdbcUrl(),
                "--spring.datasource.username=" + postgres.getUsername(),
                "--spring.datasource.password=" + postgres.getPassword())) {
            var users = context.getBean(UserRepository.class);
            var plans = context.getBean(MonthlyPlanRepository.class);
            var onboarding = context.getBean(EntryStateService.class);

            var newUser = users.saveAndFlush(new UserEntity(UUID.randomUUID(), "test|new"));
            var returningWithPlan = users.saveAndFlush(new UserEntity(UUID.randomUUID(), "test|plan"));
            var returningWithoutPlan = users.saveAndFlush(new UserEntity(UUID.randomUUID(), "test|empty"));
            var otherUser = users.saveAndFlush(new UserEntity(UUID.randomUUID(), "test|other"));
            plans.saveAndFlush(new MonthlyPlanEntity("january-plan", 2026, (short) 1, returningWithPlan));
            plans.saveAndFlush(new MonthlyPlanEntity("old-plan", 2025, (short) 12, returningWithoutPlan));
            plans.saveAndFlush(new MonthlyPlanEntity("other-plan", 2026, (short) 1, otherUser));
            // Complete through a managed transaction to simulate HAB-97's persisted state.
            new org.springframework.transaction.support.TransactionTemplate(
                    context.getBean(org.springframework.transaction.PlatformTransactionManager.class))
                    .executeWithoutResult(status -> users.findByAuthenticatedUserId(returningWithoutPlan.getId())
                            .orElseThrow().completeOnboarding());

            assertEquals(false, onboarding.get(newUser.getId()).onboardingCompleted());
            assertEquals(false, onboarding.get(newUser.getId()).hasCurrentMonthPlan());
            assertEquals(false, onboarding.get(returningWithPlan.getId()).onboardingCompleted());
            assertEquals(true, onboarding.get(returningWithPlan.getId()).hasCurrentMonthPlan());
            assertEquals(true, onboarding.get(returningWithoutPlan.getId()).onboardingCompleted());
            assertEquals(false, onboarding.get(returningWithoutPlan.getId()).hasCurrentMonthPlan());
            assertEquals(false, onboarding.get(otherUser.getId()).onboardingCompleted());
        }
    }
}
