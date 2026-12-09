# HAB-97 — Persist onboarding completion

The authenticated mobile app calls `PUT /api/v1/onboarding/completion` after
either finishing or skipping onboarding. The request has no body or user ID.
HAB-96 validates the bearer token; the controller resolves its subject to the
backend's stable user UUID. The endpoint returns 204 whether the user was newly
completed or had already completed onboarding. A missing or invalid token gets
the resource server's 401 Bearer response.

## Study order and changed files

1. `src/main/resources/db/migration/V3__add_onboarding_completed.sql` adds a
   required, false-by-default column to existing and new PostgreSQL users.
2. `src/main/java/com/habitflow/backend/user/entity/UserEntity.java` maps the
   column and supplies the one-way completion method.
3. `src/main/java/com/habitflow/backend/onboarding/OnboardingService.java` loads
   the authenticated user's row and completes it inside one transaction.
4. `src/main/java/com/habitflow/backend/onboarding/controller/OnboardingController.java`
   connects the validated JWT, HAB-96 subject-to-UUID resolver, and service.
5. `src/main/resources/openapi/habitflow-v1.yaml` defines the HTTP operation.
6. `pom.xml` adds Spring Security's test support for authenticated MVC requests;
   `src/main/java/com/habitflow/backend/config/SecurityConfig.java` explicitly
   enables the existing filter chain in the MVC test slice.
7. `src/test/java/com/habitflow/backend/onboarding/OnboardingControllerTests.java`,
   `src/test/java/com/habitflow/backend/onboarding/OnboardingPersistenceIT.java`,
   `src/test/java/com/habitflow/backend/config/DatabaseMigrationIT.java`, and
   `src/test/java/com/habitflow/backend/HabitflowBackendApplicationTests.java`
   verify the HTTP boundary, restart persistence, V3 migration, and test-profile
   startup respectively. The rollback test fixture moves to
   `src/test/resources/db/migration-tests/rollback/V4__transactional_failure.sql`
   so its version follows the new production migration.
8. `docs/onboarding-persistence.md` connects these pieces and records the
   verification commands.

```text
Bearer token → Spring Security → validated JWT sub
             → AuthenticatedUserService → internal users.id
             → OnboardingService transaction → users.onboarding_completed
```

`UserEntity.completeOnboarding()` changes false to true only once. Hibernate
persists that change at transaction commit through dirty checking. The service
loads the row by the UUID resolved from the token, never by a request-supplied
identifier. Completing one user cannot change another user's row. No additional
schema objects or account-linking rules are introduced.

HAB-98 will add the entry-state read and current-month plan-presence rules.
The mobile app does not call this endpoint yet; frontend API integration is
separate work.

## Verification

Select Java 21, then run:

```bash
JAVA_HOME="$(/usr/libexec/java_home -v 21)" ./mvnw test
JAVA_HOME="$(/usr/libexec/java_home -v 21)" ./mvnw clean verify -Pintegration-tests
```

The integration test starts a Spring persistence context with a PostgreSQL 17
Testcontainer, completes one of two users twice, closes the context, then
starts a new context against the same database. The completed user remains true
and the other user remains false. Controller tests cover 401 without a token,
204 for repeated authenticated calls, and distinct user IDs.

Learning checkpoint: Why must the controller resolve the token's subject to an
internal UUID before calling the service? Why does a repeated PUT return 204
without changing the stored completion value?
