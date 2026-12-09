# HAB-98 — Authenticated entry state

`GET /api/v1/users/me/entry-state` returns `onboardingCompleted` and
`hasCurrentMonthPlan` for the authenticated user. The month is the UTC calendar
month on the server. A current-month plan leads to Today even when the stored
completion flag is false; otherwise, false completion leads to onboarding and
true completion without a plan leads to the create-plan empty state.

## Changed files in study order

1. `src/main/java/com/habitflow/backend/config/TimeConfig.java` provides the UTC
   clock used to choose a month. An injectable clock makes the boundary testable.
2. `src/main/java/com/habitflow/backend/onboarding/dto/EntryStateResponse.java`
   defines the two booleans returned to the mobile client.
3. `src/main/java/com/habitflow/backend/onboarding/EntryStateService.java`
   reads HAB-97's stored flag and uses the existing user-scoped monthly plan
   repository. Its transaction keeps both reads in one service operation.
4. `src/main/java/com/habitflow/backend/user/controller/UserIdentityController.java`
   resolves the validated JWT subject through HAB-96 before calling the service.
5. `src/main/resources/openapi/habitflow-v1.yaml` documents the protected API.
6. `src/test/java/com/habitflow/backend/HabitflowBackendApplicationTests.java`
   mocks the database-dependent service in the database-free test profile.
7. `src/test/java/com/habitflow/backend/onboarding/EntryStateServiceTests.java`,
   `EntryStateControllerTests.java`, and `EntryStatePersistenceIT.java` verify
   UTC boundaries, the HTTP security boundary, and PostgreSQL user isolation.

```text
Bearer JWT → AuthenticatedUserService → internal user UUID
           → EntryStateService → users.onboarding_completed
                               → monthly_plans(user_id, UTC year, UTC month)
           → EntryStateResponse
```

Run `JAVA_HOME="$(/usr/libexec/java_home -v 21)" ./mvnw clean verify -Pintegration-tests`.

Checkpoint: explain why a December plan does not count in January, why another
user's January plan cannot affect the result, and why the client should route
to Today when a January plan exists even if onboarding completion is false.
