# HAB-89 persistence guide

Flyway is the sole schema owner. V1 and V2 are unchanged. Boot runs migrations
before Hibernate starts with ddl-auto=validate; open-in-view is disabled.
The Boot-managed JPA starter supplies Hibernate without a separately pinned version.
Validation checks mapped table/column compatibility, not every check constraint,
index, uniqueness rule, or business invariant. It does not replace Flyway.

## Ownership and mapping

Read the dependency/configuration changes first, then user, plan, habit/history,
and completion entities with their repositories. Finally read the test changes.
Each entity explicitly targets public. String columns use PostgreSQL TEXT
without LOB semantics, UUID uses UUID, LocalDate uses DATE, and Instant uses
TIMESTAMPTZ. TIMESTAMPTZ represents an instant, not a retained original timezone.
PostgreSQL stores microseconds; callers should not rely on nanosecond round trips.

All IDs are assigned by callers. Constructors establish identity and ownership;
neither has public mutation methods. Fields remain writable by JPA through field
access. MonthlyPlan writes user_id; Habit writes plan_id; Schedule and
HabitDefinitionVersion write habit_id; DailyCompletion maps habit_id through
@MapsId and its embedded key. No parent collections, inverse associations,
cascades or orphan removal exist. Persist parents before children.

DailyCompletionId has value equality because separate key objects identifying the
same habit/date must represent the same persistent identity. Its components have
no public setters. Habit names belong to definition versions; no mutable name is
introduced on Habit. archiveOn is the narrow habit mutation API.

User.createdAt is excluded from INSERT/UPDATE and marked generated on INSERT.
PostgreSQL NOW() supplies it and Hibernate retrieves it after insertion, including
when insertion results from merge. NOW() is PostgreSQL's transaction timestamp.
DailyCompletion.completedAt is supplied by the caller and is non-updatable.

## Lifecycle and transactions

A constructed object is transient. EntityManager.persist makes a known-new object
managed; insertion occurs when Hibernate flushes (possibly earlier for generated
values). The integration fixtures deliberately use persist in parent-first order.

With non-null assigned IDs and no version/newness strategy, Spring Data save
normally calls merge. Merge copies state into a managed instance and returns that
instance; the argument does not become managed. Always use the return value.
Merge may load the existing row or insert a missing one; it is not a declaration
that the object is new. No shared Persistable base class is introduced.

Within one persistence context, repeated retrieval of an entity identity returns
the same managed instance. Dirty checking detects managed changes, such as
archiveOn, and flush synchronizes them with SQL without a further save call.
Flush is not commit: constraints may fail at flush, and a later rollback still
undoes the transaction. clear detaches objects; changes to detached objects are
not automatically persisted.

Associations are lazy. Plan reads inside the integration transaction demonstrate
proxy initialization. Accessing unloaded associations after the persistence
context closes may fail. Future services should plan their reads and DTO mapping
inside a transaction or use a deliberate fetch strategy. Controllers remain thin
and must not expose entities; existing endpoints and DTOs are unchanged.

## Scoped reads and authorization

Named repository queries traverse completion/habit → plan → user as needed.
Plan lists order by year/month; habit and completion lists order by habit ID;
version lists order by effective date and ID. Applicable version bounds are
inclusive, limited by schedule bounds, and use the schedule end when effectiveTo
is null. The result is a list: overlapping versions are possible in this schema.
No mapping claims database-enforced coverage or non-overlap.

Inherited findById, findAll, save, delete, batch operations and reference lookups
remain unscoped. User authSubject lookup is for trusted future identity resolution.
Repository scoping reduces accidental cross-user reads but is not authentication
or an authorization boundary: an arbitrary caller-supplied user ID is not trusted.

Future services must obtain the authenticated user ID, use scoped reads, verify
ownership and parent references before writes, and perform checks and writes in
one transaction. Public API immutability and non-updatable columns do not authorize
a write or protect against arbitrary SQL.

Generic save is not atomic INSERT ... ON CONFLICT DO NOTHING. In particular,
merging an existing completion must not be presented as implementing concurrent
deduplication. The non-updatable timestamp preserves the stored original during
ordinary entity updates; a merged in-memory object can temporarily contain the
caller-supplied timestamp until reloaded. Future completion workflows need an
authorized atomic insert-if-absent operation. No such workflow, authentication
mechanism, business service, or optimistic-lock column is introduced here.

## Verification

Java 21 commands:

- ./mvnw clean test — 32 tests passed; the test profile has no datasource, Flyway,
  entity manager factory or Spring Data repositories.
- ./mvnw clean verify -Pintegration-tests — 32 ordinary tests and 5 integration
  tests passed, including the existing migration checks.

JpaPersistenceIT starts a minimal Boot persistence context with an explicit
persistence-it profile and PostgreSQL 17 Testcontainer connection properties.
No local/dev profile or practice database is used. Flyway applies V1/V2 and the
actual Hibernate EntityManagerFactory validates the mappings. Tests cover all
six entity types, UUID/string/composite identity, generated timestamp retrieval,
nullable dates, microsecond Instant values, every scoped query, overlapping and
inclusive version ranges, managed identity, dirty checking, lazy association
initialization, merge return semantics, completion timestamp preservation, and
failure to cascade persistence to an unsaved parent.

These checks do not prove concurrent completion insertion semantics, timeline
coverage, or application authorization; those remain future service/workflow work.

Learning checkpoint: which entity writes each foreign key? Why does an embedded
key require value equality? When does dirty checking issue SQL? Why must lazy
reads be planned around transactions? Why is accepting a user ID insufficient
authorization?
