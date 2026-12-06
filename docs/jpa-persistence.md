# Persistence guide — HAB-89 and HAB-90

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
- ./mvnw clean verify -Pintegration-tests — 32 ordinary tests and 10 integration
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

## HAB-90: service transaction boundaries

A future application service should define one transaction around the complete
unit of work: resolve the authenticated owner, load owned records, check rules,
apply changes, and map the response DTO. Repository calls alone do not define
this entire business operation. With Spring's usual proxy-based transactions,
an externally invoked @Transactional service method establishes the boundary;
self-invocation bypasses that proxy. Unchecked exceptions normally cause rollback;
checked exceptions require an explicit rollback policy when rollback is needed.

```text
Begin → scoped load → managed habit → archiveOn(date)
      → dirty checking → flush SQL → commit
      → new transaction/context observes the change

Begin → update habit + persist another habit → flush both
      → runtime exception → rollback both
      → new transaction/context sees original state and no inserted child
```

HAB-90 uses TransactionTemplate to demonstrate these boundaries without adding a
business service solely for tests. Each invocation obtains a separate
transaction-bound EntityManager. Outcome verification occurs after the writing
context closes. Unique fixtures are committed only to the disposable container.

## Flush versus commit: practical visibility

Changing a managed entity changes Java state immediately. Dirty checking writes
the change at flush; normal commit also flushes pending changes. Queries may
trigger an automatic flush, so SQL is not restricted to the moment of commit.

```text
Writer transaction                    Independent READ COMMITTED observer
archiveOn(date)
flush UPDATE
clear and reload → date                SELECT → previous committed value
COMMIT
                                      fresh SELECT → date
```

The test reloads after clearing the writer's context to prove that SQL reached
PostgreSQL. A separate physical connection still sees the previous committed
value. A new persistence context observes the change after commit. A second
managed mutation commits without either save or explicit flush, proving
commit-time dirty checking. A separate scenario flushes an update and insert,
then throws a runtime exception; neither change survives rollback.

Flush does not commit, end the transaction, or release its locks. It can surface
constraint errors earlier. Rollback does not restore the fields of Java objects
already held by application code; discard failed contexts and reload authoritative
state when needed.

## Managed and detached objects: which instance matters?

A persistence context tracks one managed instance per entity identity. It is not
a global cache. A fresh context can represent the same database row with a
different Java object. HAB-89 already tests identity within a context; HAB-90
extends this to the consequences of detachment.

```text
new entity → persist(entity) → same instance is managed
scoped load → managed → detach / context closes → detached

detached input → merge(input) → managed copy returned
      │                             │
      └─ later mutations ignored    └─ later mutations dirty-checked
```

For known-new assigned identifiers, persist explicitly expresses insertion.
Parents must already be persistent because there are no cascades. Existing
HAB-89 fixtures demonstrate this path. A duplicate identity is an error, not an
instruction to update an existing row.

Spring Data save uses merge by default for this model's assigned IDs. HAB-90
loads a habit, detaches it, verifies EntityManager.contains is false, and changes
archivedAt. Committing does not store that detached change. In a later transaction,
save returns a managed copy containing the detached state. Changing that returned
copy is persisted; changing the original input again is ignored. A fresh context
confirms the managed copy's final value.

For production updates, prefer loading the authorized entity and applying a
narrow domain mutation inside the service transaction. Blindly merging objects
constructed from request data can copy unwanted state and does not authorize a
write. Completion merge still does not implement atomic insert-if-absent.

## Lazy loading and persistence-context lifetime

Transactions and persistence contexts are distinct concepts. In this application's
intended transaction-scoped usage, completing the transaction also closes its
context. Lazy initialization requires the associated open context; starting a new
transaction does not reconnect an old detached proxy.

HAB-89 already demonstrates lazy initialization inside a transaction. HAB-90
confirms that reading an uninitialized plan's year after context closure throws
LazyInitializationException. A plan initialized before closure remains readable.
This does not initialize every association: the plan's user may still be unloaded.

Plan the data required by a response, fetch it deliberately, and map to a DTO
inside the service transaction. Open-in-view remains disabled.

## N+1: measured SQL and a scoped fetch strategy

An ownership-filtering join does not imply fetching the associated entity.
The existing user-scoped habit query loads habits; accessing plan fields may
issue additional SELECTs. For three habits in three distinct plans, the measured
baseline is:

```text
SELECT owned habits                       1 statement
read habit 1 → plan.year / plan.month      1 statement
read habit 2 → plan.year / plan.month      1 statement
read habit 3 → plan.year / plan.month      1 statement
                                          4 total
```

The alternative fetches the needed to-one association in the initial query:

```jpql
select h
from HabitEntity h
join fetch h.plan p
where p.user.id = :userId
order by h.id
```

The same traversal measured **1 SELECT**, with identical results and ordering.
Both approaches were tested for each of two owners, excluding the other's rows.
The fetch query remains a test/documentation example for a future repository use
case; no unused production repository method was introduced.

Counts use Hibernate's prepared-statement counter over the query and association
traversal in fresh contexts. These measured intervals contain only SELECTs;
fixture setup, commit and verification SQL are excluded. The HQL execution
counter alone can miss lazy entity loads. Statistics, disabled second-level/query
caches and disabled batch fetching are confined to the integration context.
Tests in the class execute serially. Global lazy mappings remain unchanged.

Distinct plans are deliberate: habits sharing a plan can reuse the first-level
cache and hide N+1. These counts describe this controlled scenario, not every
production query. Caching, batch fetching and association cardinality affect
actual workloads.

Choose a query-specific JOIN FETCH or EntityGraph when a use case needs related
entities; consider a DTO projection when only selected values are needed. This
to-one plan fetch does not multiply habit rows. Collection fetch joins require
separate care with row multiplication and pagination. Globally eager associations
are not a general performance solution.

## HAB-90 verification and learning checkpoints

Java 21 verification passed:

- ./mvnw clean test: 32 tests, no failures, errors or skips.
- ./mvnw clean verify -Pintegration-tests: 32 ordinary tests and 10 integration
  tests, no failures, errors or skips.
- JpaPersistenceIT: the two original HAB-89 scenarios plus five HAB-90 scenarios.
- Measured SELECT count for each owner: baseline 4; JOIN FETCH 1.

The five additions cover commit/flush visibility, rollback after flush,
detach/merge, lazy access after context closure, and N+1 prevention. The remaining
three integration tests retain existing Flyway migration coverage. No production
classes, repository methods, dependencies, mappings or applied migrations changed.

Learning checkpoints:

- What work must succeed or fail together at the service boundary?
- Why can a successful SQL UPDATE disappear on rollback?
- Why does a managed archiveOn mutation need no save?
- How does detachment change what Hibernate tracks?
- Which instance should callers use after merge?
- Why does a new transaction not repair a detached lazy proxy?
- Why can shared plans hide N+1 during development?
- How does JOIN FETCH differ from an ownership-filtering join?
- Why must the optimized query retain the owner predicate and ordering?
