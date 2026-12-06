package com.habitflow.backend.config;

import com.habitflow.backend.user.entity.*;
import com.habitflow.backend.user.repository.*;
import com.habitflow.backend.plan.entity.*;
import com.habitflow.backend.plan.repository.*;
import com.habitflow.backend.habit.entity.*;
import com.habitflow.backend.habit.repository.*;
import com.habitflow.backend.completion.entity.*;
import com.habitflow.backend.completion.repository.*;
import jakarta.persistence.*;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.*;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.testcontainers.junit.jupiter.*;
import org.testcontainers.postgresql.PostgreSQLContainer;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
class JpaPersistenceIT {
    @Container
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17");
    static ConfigurableApplicationContext context;
    static EntityManagerFactory emf;
    static final LocalDate DAY = LocalDate.of(2026, 1, 10);
    static final Instant TIME = Instant.parse("2026-01-10T12:34:56.123456Z");

    @SpringBootConfiguration
    @EnableAutoConfiguration
    @EntityScan("com.habitflow.backend")
    @EnableJpaRepositories("com.habitflow.backend")
    static class PersistenceApplication {}

    @BeforeAll
    static void start() {
        context = new SpringApplicationBuilder(PersistenceApplication.class).run(
                "--spring.profiles.active=persistence-it",
                "--spring.main.web-application-type=none",
                "--spring.datasource.url=" + postgres.getJdbcUrl(),
                "--spring.datasource.username=" + postgres.getUsername(),
                "--spring.datasource.password=" + postgres.getPassword());
        emf = context.getBean(EntityManagerFactory.class);
        assertEquals("validate", context.getEnvironment().getProperty("spring.jpa.hibernate.ddl-auto"));
    }

    @AfterAll
    static void stop() { if (context != null) context.close(); }

    private static <T> T repo(Class<T> type) { return context.getBean(type); }

    @Test
    void validatesMappingsRoundTripsAndScopesEveryQuery() {
        new TransactionTemplate(repo(PlatformTransactionManager.class)).executeWithoutResult(status -> {
            EntityManager em = org.springframework.orm.jpa.EntityManagerFactoryUtils.getTransactionalEntityManager(emf);
            UUID owner = UUID.randomUUID(), foreign = UUID.randomUUID();
            for (var userId : List.of(owner, foreign)) {
                String prefix = userId.toString();
                var user = new UserEntity(userId, prefix);
                em.persist(user);
                var plan = new MonthlyPlanEntity(prefix, 2026, (short) 1, user);
                em.persist(plan);
                var habit = new HabitEntity(prefix, DAY, null, plan);
                em.persist(habit);
                em.persist(new ScheduleEntity(prefix, "daily", DAY, DAY.plusDays(10), habit));
                em.persist(new HabitDefinitionVersionEntity(prefix + "-a", "Read", DAY, DAY.plusDays(2), habit));
                em.persist(new HabitDefinitionVersionEntity(prefix + "-b", "Read more", DAY.plusDays(2), null, habit));
                em.persist(new DailyCompletionEntity(habit, DAY, TIME));
                em.flush();
                assertNotNull(user.getCreatedAt());
                assertEquals(user.getCreatedAt(), em.createNativeQuery(
                        "select created_at from public.users where id = :id", Instant.class)
                        .setParameter("id", userId).getSingleResult());
            }
            em.clear();
            String id = owner.toString(), other = foreign.toString();
            var users = repo(UserRepository.class);
            assertEquals(id, users.findByAuthenticatedUserId(owner).orElseThrow().getAuthSubject());
            assertEquals(owner, users.findByAuthSubject(id).orElseThrow().getId());
            assertTrue(users.findByAuthenticatedUserId(UUID.randomUUID()).isEmpty());
            var plans = repo(MonthlyPlanRepository.class);
            assertEquals(List.of(id), plans.findAllByUserId(owner).stream().map(MonthlyPlanEntity::getId).toList());
            assertEquals(id, plans.findByUserIdAndYearAndMonth(owner, 2026, (short) 1).orElseThrow().getId());
            assertTrue(plans.findByIdAndUserId(other, owner).isEmpty());
            assertEquals(id, plans.findByIdAndUserId(id, owner).orElseThrow().getId());
            em.clear();
            var habits = repo(HabitRepository.class);
            var habit = habits.findByIdAndUserId(id, owner).orElseThrow();
            assertFalse(Hibernate.isInitialized(habit.getPlan()));
            assertEquals(2026, habit.getPlan().getYear());
            assertTrue(Hibernate.isInitialized(habit.getPlan()));
            assertSame(habit, em.find(HabitEntity.class, id));
            assertEquals(DAY, habit.getCreatedAt());
            assertNull(habit.getArchivedAt());
            assertEquals(List.of(id), habits.findAllByUserId(owner).stream().map(HabitEntity::getId).toList());
            assertEquals(1, habits.findAllByPlanIdAndUserId(id, owner).size());
            assertTrue(habits.findAllByPlanIdAndUserId(other, owner).isEmpty());
            assertTrue(habits.findByIdAndUserId(other, owner).isEmpty());
            habit.archiveOn(DAY.plusDays(5));
            em.flush();
            em.clear();
            assertEquals(DAY.plusDays(5), habits.findByIdAndUserId(id, owner).orElseThrow().getArchivedAt());
            var schedules = repo(ScheduleRepository.class);
            assertEquals("daily", schedules.findByHabitIdAndUserId(id, owner).orElseThrow().getRecurrence());
            assertTrue(schedules.findByHabitIdAndUserId(other, owner).isEmpty());
            var versions = repo(HabitDefinitionVersionRepository.class);
            assertEquals(List.of(id + "-a", id + "-b"), versions.findAllByHabitIdAndUserId(id, owner)
                    .stream().map(HabitDefinitionVersionEntity::getId).toList());
            assertTrue(versions.findAllByHabitIdAndUserId(other, owner).isEmpty());
            assertEquals(1, versions.findApplicableByHabitIdAndUserId(id, owner, DAY).size());
            assertEquals(2, versions.findApplicableByHabitIdAndUserId(id, owner, DAY.plusDays(2)).size());
            assertEquals(1, versions.findApplicableByHabitIdAndUserId(id, owner, DAY.plusDays(10)).size());
            assertTrue(versions.findApplicableByHabitIdAndUserId(id, owner, DAY.minusDays(1)).isEmpty());
            assertTrue(versions.findApplicableByHabitIdAndUserId(id, owner, DAY.plusDays(11)).isEmpty());
            assertTrue(versions.findApplicableByHabitIdAndUserId(other, owner, DAY).isEmpty());
            var completions = repo(DailyCompletionRepository.class);
            var key = new DailyCompletionId(id, DAY);
            assertEquals(key, new DailyCompletionId(id, DAY));
            assertEquals(key.hashCode(), new DailyCompletionId(id, DAY).hashCode());
            assertEquals(List.of(key), completions.findAllByUserIdAndCompletionDate(owner, DAY)
                    .stream().map(DailyCompletionEntity::getId).toList());
            assertEquals(TIME, completions.findByIdAndUserId(key, owner).orElseThrow().getCompletedAt());
            assertTrue(completions.findByIdAndUserId(new DailyCompletionId(other, DAY), owner).isEmpty());
            // Default save merges assigned IDs and returns the managed copy.
            var detached = new DailyCompletionEntity(em.getReference(HabitEntity.class, id), DAY, TIME.plusSeconds(60));
            var merged = completions.saveAndFlush(detached);
            assertNotSame(detached, merged);
            em.clear();
            assertEquals(TIME, completions.findByIdAndUserId(key, owner).orElseThrow().getCompletedAt());
            var newUser = new UserEntity(UUID.randomUUID(), "merge-user");
            var managedUser = users.saveAndFlush(newUser);
            assertNotSame(newUser, managedUser);
            assertNotNull(managedUser.getCreatedAt());
            status.setRollbackOnly();
        });
    }

    @Test
    void childPersistDoesNotCascadeToTransientParent() {
        EntityManager em = emf.createEntityManager();
        try {
            em.getTransaction().begin();
            var user = new UserEntity(UUID.randomUUID(), "unsaved");
            assertThrows(RuntimeException.class, () -> {
                em.persist(new MonthlyPlanEntity("unsaved-plan", 2026, (short) 1, user));
                em.flush();
            });
        } finally {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            em.close();
        }
    }
}
