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

@org.junit.jupiter.api.parallel.Execution(org.junit.jupiter.api.parallel.ExecutionMode.SAME_THREAD)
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
                "--spring.jpa.properties.hibernate.generate_statistics=true",
                "--spring.jpa.properties.hibernate.cache.use_second_level_cache=false",
                "--spring.jpa.properties.hibernate.cache.use_query_cache=false",
                "--spring.jpa.properties.hibernate.default_batch_fetch_size=0",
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
    // Each invocation starts and closes a separate transaction-bound persistence context.
    private static <T> T transaction(java.util.function.Function<EntityManager, T> work) {
        return new TransactionTemplate(repo(PlatformTransactionManager.class)).execute(status ->
                work.apply(Objects.requireNonNull(
                        org.springframework.orm.jpa.EntityManagerFactoryUtils.getTransactionalEntityManager(emf))));
    }

    private record Fixture(UUID owner, List<String> habitIds) {}

    private static Fixture committedFixture(int count) {
        UUID owner = UUID.randomUUID();
        return transaction(em -> {
            var user = new UserEntity(owner, owner.toString());
            em.persist(user);
            var ids = new ArrayList<String>();
            for (int i = 1; i <= count; i++) {
                String id = owner + "-habit-" + i;
                var plan = new MonthlyPlanEntity(owner + "-plan-" + i, 2026, (short) i, user);
                em.persist(plan);
                em.persist(new HabitEntity(id, DAY, null, plan));
                ids.add(id);
            }
            return new Fixture(owner, List.copyOf(ids));
        });
    }

    private static HabitEntity ownedHabit(Fixture fixture) {
        return repo(HabitRepository.class).findByIdAndUserId(
                fixture.habitIds().getFirst(), fixture.owner()).orElseThrow();
    }

    @Test
    void dirtyCheckingCommitsWithoutSaveAndFlushDoesNotPublishUncommittedChanges() {
        var fixture = committedFixture(1);
        EntityManager[] writer = new EntityManager[1];
        transaction(em -> {
            writer[0] = em;
            ownedHabit(fixture).archiveOn(DAY.plusDays(1)); // No save call.
            em.flush();
            em.clear();
            assertEquals(DAY.plusDays(1), ownedHabit(fixture).getArchivedAt());
            // Independent physical connection observes only committed data.
            try (var connection = java.sql.DriverManager.getConnection(
                    postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())) {
                connection.setTransactionIsolation(java.sql.Connection.TRANSACTION_READ_COMMITTED);
                try (var statement = connection.prepareStatement("""
                        select h.archived_at from public.habits h
                        join public.monthly_plans p on p.id = h.plan_id
                        where h.id = ? and p.user_id = ?
                        """)) {
                    statement.setString(1, fixture.habitIds().getFirst());
                    statement.setObject(2, fixture.owner());
                    try (var rows = statement.executeQuery()) {
                        assertTrue(rows.next());
                        assertNull(rows.getDate(1));
                    }
                }
            } catch (java.sql.SQLException exception) {
                throw new AssertionError(exception);
            }
            return null;
        });
        assertFalse(writer[0].isOpen());
        transaction(em -> {
            assertNotSame(writer[0], em);
            assertEquals(DAY.plusDays(1), ownedHabit(fixture).getArchivedAt());
            // Commit itself must flush this second managed mutation.
            ownedHabit(fixture).archiveOn(DAY.plusDays(2));
            return null;
        });
        transaction(em -> {
            assertEquals(DAY.plusDays(2), ownedHabit(fixture).getArchivedAt());
            return null;
        });
    }

    @Test
    void runtimeFailureRollsBackFlushedUpdateAndInsert() {
        var fixture = committedFixture(1);
        String childId = fixture.owner() + "-rolled-back";
        var failure = new IllegalStateException("intentional transaction failure");
        EntityManager[] writer = new EntityManager[1];
        assertSame(failure, assertThrows(IllegalStateException.class, () -> transaction(em -> {
            writer[0] = em;
            var habit = ownedHabit(fixture);
            habit.archiveOn(DAY.plusDays(3));
            em.persist(new HabitEntity(childId, DAY, null, habit.getPlan()));
            em.flush();
            em.clear();
            assertEquals(DAY.plusDays(3), ownedHabit(fixture).getArchivedAt());
            assertTrue(repo(HabitRepository.class).findByIdAndUserId(childId, fixture.owner()).isPresent());
            throw failure;
        })));
        assertFalse(writer[0].isOpen());
        transaction(em -> {
            assertNotSame(writer[0], em);
            assertNull(ownedHabit(fixture).getArchivedAt());
            assertTrue(repo(HabitRepository.class).findByIdAndUserId(childId, fixture.owner()).isEmpty());
            return null;
        });
    }

    @Test
    void detachedMutationIsIgnoredAndMergeTracksOnlyReturnedInstance() {
        var fixture = committedFixture(1);
        var detached = transaction(em -> {
            var habit = ownedHabit(fixture);
            assertTrue(em.contains(habit));
            em.detach(habit);
            assertFalse(em.contains(habit));
            habit.archiveOn(DAY.plusDays(1));
            return habit;
        });
        transaction(em -> {
            assertNull(ownedHabit(fixture).getArchivedAt());
            return null;
        });
        transaction(em -> {
            assertFalse(em.contains(detached));
            var managed = repo(HabitRepository.class).save(detached);
            assertNotSame(detached, managed);
            assertTrue(em.contains(managed));
            assertFalse(em.contains(detached));
            assertEquals(DAY.plusDays(1), managed.getArchivedAt());
            managed.archiveOn(DAY.plusDays(2));
            detached.archiveOn(DAY.plusDays(3));
            assertEquals(DAY.plusDays(2), managed.getArchivedAt());
            return null;
        });
        transaction(em -> {
            assertEquals(DAY.plusDays(2), ownedHabit(fixture).getArchivedAt());
            return null;
        });
    }

    @Test
    void lazyAccessAfterContextClosureRequiresPriorInitialization() {
        var fixture = committedFixture(1);
        var unloaded = transaction(em -> {
            var habit = ownedHabit(fixture);
            assertFalse(Hibernate.isInitialized(habit.getPlan()));
            return habit;
        });
        assertThrows(org.hibernate.LazyInitializationException.class, () -> unloaded.getPlan().getYear());
        var initialized = transaction(em -> {
            var habit = ownedHabit(fixture);
            assertEquals(2026, habit.getPlan().getYear());
            return habit;
        });
        assertTrue(Hibernate.isInitialized(initialized.getPlan()));
        assertEquals(2026, initialized.getPlan().getYear());
    }

    private record HabitPlanView(String habitId, Integer year, Short month) {}
    private record MeasuredRead(List<HabitPlanView> rows, long statements) {}

    private static MeasuredRead measureHabitPlans(UUID owner, boolean fetchPlan) {
        return transaction(em -> {
            var statistics = emf.unwrap(org.hibernate.SessionFactory.class).getStatistics();
            long before = statistics.getPrepareStatementCount();
            var habits = fetchPlan
                    ? em.createQuery("""
                            select h from HabitEntity h join fetch h.plan p
                            where p.user.id = :userId order by h.id
                            """, HabitEntity.class).setParameter("userId", owner).getResultList()
                    : repo(HabitRepository.class).findAllByUserId(owner);
            var rows = habits.stream().map(h -> new HabitPlanView(
                    h.getId(), h.getPlan().getYear(), h.getPlan().getMonth())).toList();
            return new MeasuredRead(rows, statistics.getPrepareStatementCount() - before);
        });
    }

    @Test
    void joinFetchRemovesMeasuredNPlusOneAndPreservesOwnershipAndOrdering() {
        var owner = committedFixture(3);
        var foreign = committedFixture(3);
        for (var fixture : List.of(owner, foreign)) {
            var baseline = measureHabitPlans(fixture.owner(), false);
            var optimized = measureHabitPlans(fixture.owner(), true);
            assertEquals(fixture.habitIds(), baseline.rows().stream().map(HabitPlanView::habitId).toList());
            assertEquals(baseline.rows(), optimized.rows());
            assertEquals(4L, baseline.statements());
            assertEquals(1L, optimized.statements());
            System.out.printf("HAB-90 SQL SELECT counts: baseline=%d, join-fetch=%d%n",
                    baseline.statements(), optimized.statements());
        }
    }

}
