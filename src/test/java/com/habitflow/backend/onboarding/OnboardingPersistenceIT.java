package com.habitflow.backend.onboarding;

import com.habitflow.backend.user.entity.UserEntity;
import com.habitflow.backend.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Testcontainers
class OnboardingPersistenceIT {

    @Container
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17");

    @SpringBootConfiguration
    @EnableAutoConfiguration
    @EntityScan("com.habitflow.backend.user.entity")
    @EnableJpaRepositories("com.habitflow.backend.user.repository")
    @Import(OnboardingService.class)
    static class PersistenceApplication {
    }

    private ConfigurableApplicationContext startApplication() {
        return new SpringApplicationBuilder(PersistenceApplication.class).run(
                "--spring.main.web-application-type=none",
                "--spring.datasource.url=" + postgres.getJdbcUrl(),
                "--spring.datasource.username=" + postgres.getUsername(),
                "--spring.datasource.password=" + postgres.getPassword());
    }

    @Test
    void completionSurvivesApplicationRestartAndDoesNotChangeOtherUser() {
        UUID completedUser = UUID.randomUUID();
        UUID otherUser = UUID.randomUUID();

        try (var firstApplication = startApplication()) {
            var users = firstApplication.getBean(UserRepository.class);
            var onboarding = firstApplication.getBean(OnboardingService.class);
            users.saveAndFlush(new UserEntity(completedUser, "test|completed"));
            users.saveAndFlush(new UserEntity(otherUser, "test|other"));

            onboarding.complete(completedUser);
            onboarding.complete(completedUser);

            assertTrue(users.findByAuthenticatedUserId(completedUser).orElseThrow().isOnboardingCompleted());
            assertFalse(users.findByAuthenticatedUserId(otherUser).orElseThrow().isOnboardingCompleted());
        }

        try (var restartedApplication = startApplication()) {
            var users = restartedApplication.getBean(UserRepository.class);
            assertTrue(users.findByAuthenticatedUserId(completedUser).orElseThrow().isOnboardingCompleted());
            assertFalse(users.findByAuthenticatedUserId(otherUser).orElseThrow().isOnboardingCompleted());
        }
    }
}
