# HAB-86 — Database schema and SQL practice

This is the agreed PostgreSQL 17 practice design, not an application migration.
HAB-87 will introduce Flyway separately. The supplied frontend contracts are the source
for domain mapping; no access to the separate frontend repository is required.

## Study order

1. `docs/database-schema.md` (this file): domain contracts, relationships, constraints,
   time semantics and transaction requirements. Builds on the Compose PostgreSQL setup
   and earlier service/API exercises.
2. `docs/sql/hab-86-practice.sql`: executable DDL, fixtures, joins and constraint exercises.
   Applies the concepts above to the existing isolated practice schema.

These are the only changed files. Existing `compose.yaml` supplies PostgreSQL.

## Relationships

```mermaid
erDiagram
    users ||--o{ monthly_plans : owns
    monthly_plans ||--o{ habits : contains
    habits ||--|| schedules : schedules
    habits ||--|{ habit_definition_versions : versions
    habits ||--o{ daily_completions : completes
    users {
        uuid id PK
        text auth_subject UK
        timestamptz created_at
    }
    monthly_plans z
        text id PK
        uuid user_id FK
        integer year
        smallint month
    }
    habits {
        text id PK
        text plan_id FK
        date created_at
        date archived_at
    }
    schedules {
        text id PK
        text habit_id FK,UK
        text recurrence
        date start_date
        date end_date
    }
    habit_definition_versions {
        text id PK
        text habit_id FK
        text name
        date effective_from
        date effective_to
    }
    daily_completions {
        text habit_id PK,FK
        date completion_date PK
        timestamptz completed_at
    }
```

The ERD shows required business cardinalities. PostgreSQL currently enforces at most
one schedule per habit, not the mandatory existence of a schedule or version.

## Exact table definitions

All primary keys imply NOT NULL and uniqueness. Nullable columns are explicitly
identified below; all other columns are required. These definitions also appear in
the executable script, schema-qualified to avoid public-schema writes.

### users

```sql
CREATE TABLE users (
    id UUID PRIMARY KEY, auth_subject TEXT NOT NULL UNIQUE, created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
```

### monthly_plans

```sql
CREATE TABLE monthly_plans (
    id TEXT PRIMARY KEY, user_id UUID NOT NULL REFERENCES users(id), year INTEGER NOT NULL CHECK (year BETWEEN 1 AND 9999), month SMALLINT NOT NULL CHECK (month BETWEEN 1 AND 12), UNIQUE (user_id, year, month)
);
```

### habits

```sql
CREATE TABLE habits (
    id TEXT PRIMARY KEY, plan_id TEXT NOT NULL REFERENCES monthly_plans(id), created_at DATE NOT NULL, archived_at DATE
);
```

### schedules

```sql
CREATE TABLE schedules (
    id TEXT PRIMARY KEY, habit_id TEXT NOT NULL UNIQUE REFERENCES habits(id), recurrence TEXT NOT NULL CHECK (recurrence = 'daily'), start_date DATE NOT NULL, end_date DATE NOT NULL, CHECK (start_date <= end_date)
);
```

### habit_definition_versions

```sql
CREATE TABLE habit_definition_versions (
    id TEXT PRIMARY KEY, habit_id TEXT NOT NULL REFERENCES habits(id), name TEXT NOT NULL CHECK (name <> ''), effective_from DATE NOT NULL, effective_to DATE, CHECK (effective_to IS NULL OR effective_to >= effective_from)
);
```

### daily_completions

```sql
CREATE TABLE daily_completions (
    habit_id TEXT NOT NULL REFERENCES habits(id), completion_date DATE NOT NULL, completed_at TIMESTAMPTZ NOT NULL, PRIMARY KEY (habit_id, completion_date)
);
```

Only `habits.archived_at` and `habit_definition_versions.effective_to` are nullable.
Only `users.created_at` has a default, NOW(). All identifiers and completion
timestamps must otherwise be supplied.

## Contract mapping and ownership

Frontend references: `src/types/monthlyPlan.ts`, `src/types/habit.ts`,
`src/types/dailyCompletion.ts`, `src/storage/habitRepository.ts`,
`src/types/README.md`, and `src/utils/habitDate.ts` in the separate frontend repository.

MonthlyPlanId, HabitId, ScheduleId and HabitDefinitionVersionId map to TEXT.
Treat them as opaque stable strings; do not replace them with database-generated IDs
during edits. Users have backend UUID identities. A new definition version gets a new
string ID. Nested Habit.schedule and Habit.versions become relational child rows.
DailyCompletion.date maps to completion_date; completedAt maps to completed_at.
Optional frontend dates map to SQL NULL.

Ownership flows users → monthly_plans → habits → schedules/versions/completions.
The unique (user_id, year, month) constraint permits one plan per user/month.
Foreign keys ensure references exist, but do not authorize access. Future repository
queries, including getHabits(planId), getCompletions(date), saves and removals, must
scope through the authenticated user's plans. Never trust a request-supplied user ID.

auth_subject assumes one identity provider/issuer. It is unique globally here.
Multiple providers would require an issuer plus subject identity policy and migration.

## Calendar dates and instants

HabitDate is a local Gregorian YYYY-MM-DD date. Lifecycle dates, schedule boundaries,
version ranges and completion_date use DATE. They are calendar labels without a timezone.
TIMESTAMPTZ stores an instant and displays it in the session timezone; it does not retain
the original timezone name or textual offset. users.created_at is an audit instant;
habits.created_at is a lifecycle calendar date despite the similar name.

Never derive completion_date from completed_at. A completion can be synced later or
recorded in a different timezone. The domain date and recorded instant are separate inputs.
Validate frontend date format/calendar validity at the API boundary.

## Schedules and historical versions

A separate schedule table preserves the frontend schedule identity and separates
recurrence/boundaries from lifecycle and naming history. UNIQUE(habit_id) prevents a
second schedule; future transactional validation must require the first one.

Only daily recurrence is supported. Schedule endpoints are inclusive and must belong
to the plan's year/month. Definition ranges are inclusive, non-overlapping and cover
the entire schedule without gaps. NULL effective_to means the schedule end, not infinity.
An edit preserves historical definitions: close the preceding range on the day before
the new range and insert a new version ID. Validate the complete resulting timeline
in one transaction, including edits made concurrently. Existing past names must remain
resolvable. Archived_at is lifecycle metadata; schedule dates determine historical eligibility.

Saving a plan/habit must preserve completion history and stable plan/habit/schedule IDs.
Copying a month creates new domain identifiers and never copies completions.

## Completion identity and atomic saves

PRIMARY KEY(habit_id, completion_date) defines one completion per habit/calendar day.
Use INSERT ... ON CONFLICT (habit_id, completion_date) DO NOTHING. The database arbitrates
concurrent inserts atomically; a check-then-insert race is unnecessary. The first saved
completed_at remains unchanged on duplicate saves.

Removing a missing completion succeeds as a no-op. Saving again after removal creates
a new row with a new timestamp. These operations still require ownership validation.
The practice script exercises deduplication without deleting stored practice data.

## Enforcement boundaries

| PostgreSQL enforces now | Future transactional application validation |
|---|---|
| Primary keys, non-null columns, unique auth_subject | Authenticated identity and ownership on every read/write |
| One plan per user/year/month; year 1–9999, month 1–12 | Schedule dates within the owning plan month |
| Valid parent references | Exactly one schedule and at least one version per habit |
| At most one schedule; recurrence daily; start <= end | Non-overlapping versions and gap-free complete schedule coverage |
| Nonempty version name; end NULL or >= start | Interpret NULL version end as schedule end; preserve history during edits |
| Composite completion uniqueness | Safe aggregate saves/copies and policies below |

The name check rejects only the empty string; whitespace-only names pass.
Row checks do not inspect other rows or tables. Serialize competing habit timeline edits,
for example by locking the parent habit in the transaction and revalidating all ranges.
Authorization and required-child creation must be in the same transaction as writes.

## Indexes

Primary keys already create unique B-tree indexes on each id and on
daily_completions(habit_id, completion_date). UNIQUE constraints additionally index
users(auth_subject), monthly_plans(user_id, year, month), and schedules(habit_id).
The plan unique index supports user and user/year/month lookup.
Foreign keys do not automatically index their referencing columns.

Proposed indexes for HAB-87/query review, not created by this exercise:

```sql
CREATE INDEX ON habits (plan_id);
CREATE INDEX ON habit_definition_versions (habit_id, effective_from);
CREATE INDEX ON daily_completions (completion_date, habit_id);
```

These support habits by plan, historical version candidates by habit/date, and date-first
completion retrieval. The completion primary key already supports habit-first histories.
Authorization joins still traverse habits and plans. Confirm query plans and workloads
before adding more indexes; effective_to filtering may remain a residual predicate.

## Unresolved policies

- Deletion: the current foreign keys default to NO ACTION (no cascade). Referenced
  parents cannot be removed while children remain. Retention, soft deletion, account
  erasure and aggregate deletion rules remain undecided.
- Future completions: whether accepted, rejected or bounded is undecided.
- Out-of-schedule completions: acceptance and correction behavior remain undecided;
  the supplied DDL permits them.
- Lifecycle ordering: relationships between created_at, archived_at and schedule
  dates require a policy; the supplied DDL adds no ordering constraint.
- Streak formulas: timezone handling, gaps, archival, missing days and month boundaries
  require explicit product rules.

## Reproduce the exercises

The PostgreSQL 17 Compose service must be running, with POSTGRES_PASSWORD supplied
to Compose as in the existing setup. Run from the backend repository root:

```bash
docker compose exec -T postgres psql -X -U habitflow -d habitflow -v ON_ERROR_STOP=1 < docs/sql/hab-86-practice.sql
```

Run the same command twice. No host psql installation is needed. The script creates only
missing objects under habitflow_practice, never drops or updates existing data, and
commits additive fixtures only after checks succeed. An unexpected error rolls back.
Catalog comparisons deliberately reject differing definitions rather than claiming
IF NOT EXISTS verified compatibility. Equivalent differently expressed CHECK constraints
may require manual review. This is a focused teaching check, not a general migration verifier.

Expected results: two habits in the INNER JOIN; the LEFT JOIN has a NULL completion for
hab86-walk; the six-table JOIN returns Read 20 pages on January 20. Notices confirm the
foreign key violation, unique violation and preserved original completion timestamp.
Existing fixture collisions cause a diagnostic or failed assertion rather than an overwrite.

## Learning checkpoint

Explain why a foreign key cannot require every habit to have a schedule.
Why does a date filter in LEFT JOIN's ON preserve an uncompleted habit?
Which name applies on January 15 versus January 16? Why must completion_date remain
independent of completed_at? Which constraint makes concurrent duplicate saves safe?

