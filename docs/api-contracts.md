# HAB-91 — API DTOs and OpenAPI v1 contract

This is a contract for future handlers, not a live API. The existing
`GET /api/habits/progress` endpoint continues to work at its original path.
The canonical machine-readable contract is
[`habitflow-v1.yaml`](../src/main/resources/openapi/habitflow-v1.yaml).

## Study order and changed files

Read the mobile `src/types/monthlyPlan.ts`, `src/types/habit.ts`,
`src/types/dailyCompletion.ts`, and `src/storage/habitRepository.ts` first.
They define stable IDs, nested habit data, independent completions and save
semantics. Then study these new backend files in dependency order:

1. `src/main/java/com/habitflow/backend/plan/dto/MonthlyPlanDto.java` — the
   three-field plan JSON shape; its ID connects habits to a plan.
2. `src/main/java/com/habitflow/backend/habit/dto/ScheduleDto.java` — daily
   recurrence and inclusive local date bounds, nested under a habit.
3. `src/main/java/com/habitflow/backend/habit/dto/HabitDefinitionVersionDto.java`
   — the dated name history; an absent or null end is open-ended.
4. `src/main/java/com/habitflow/backend/habit/dto/HabitDto.java` — assembles the
   habit, its schedule and versions, referring to the earlier DTOs and plan ID.
5. `src/main/java/com/habitflow/backend/completion/dto/DailyCompletionDto.java`
   — read result keyed by habit ID and local date, corresponding to
   `DailyCompletionEntity` and its embedded ID.
6. `src/main/java/com/habitflow/backend/completion/dto/SaveCompletionRequest.java`
   — write body containing only the UTC check-in time; the URL supplies the key.
7. `src/main/resources/openapi/habitflow-v1.yaml` — combines those shapes into
   versioned operations, response codes and HTTP error contracts.
8. `src/test/java/com/habitflow/backend/ApiDtoSerializationTests.java` — checks
   JSON names, nesting, date formats, timestamp format and record round trips.
9. `docs/api-contracts.md` — explains the mapping and provides a learning
   checkpoint and reproducible commands.

DTOs are external contracts. The JPA entities remain persistence models and
must not be returned directly by controllers. Java `LocalDate` maps to a
`YYYY-MM-DD` local calendar key. Java `Instant` maps to an ISO 8601 UTC timestamp
with `Z`. The check-in's local date can differ from its timestamp's UTC date;
never derive one from the other. Optional `archivedAt` and `effectiveTo` accept
absent or null values; the current DTO serializer emits null values.

## HTTP contract

`GET /api/v1/plans` and `GET /api/v1/habits` return arrays, including `[]`
when empty. Habits may be filtered by `planId`. `PUT /api/v1/plans/{id}` and
`PUT /api/v1/habits/{id}` create or replace by stable ID; the body ID must match
the path ID. A successful create returns 201 and a replacement returns 200,
both with the resource JSON. A conflict such as a second plan for the same
user and month returns 409. A missing or inaccessible referenced plan returns
404. The specification declares HTTP bearer authentication. HAB-95 will define
token validation and how the authenticated user maps to stored resources.

`GET /api/v1/completions?date=YYYY-MM-DD` returns that local day's records.
`PUT /api/v1/completions/{habitId}/{date}` takes `{ "completedAt": "...Z" }`.
It returns 201 on insertion, or 200 with the original record when the key
already exists; repeated and concurrent writes preserve the first timestamp.
`DELETE` on the same URL returns 204 whether a record existed or not.
Malformed dates and bodies return 400. Errors use `application/problem+json`.
Handler implementation and Bean Validation are later work under the roadmap.

Request flow once handlers exist:

```text
mobile JSON → v1 controller/DTO → service → repository → entity/database
                                      ↓
mobile JSON ← response DTO ←───────────┘
```

## Verification and learning checkpoint

With Java 21 selected, run `./mvnw test`. Validate the static specification
with `npx --yes @redocly/cli lint src/main/resources/openapi/habitflow-v1.yaml`.
The serialization test demonstrates a `2026-11-16` local check-in with a
`2026-11-15T22:30:00Z` timestamp.

Checkpoint: Which two fields form the database key in `DailyCompletionEntity`?
Why does a repeated completion PUT return the first timestamp, and why is it
incorrect to derive `date` from `completedAt`?
