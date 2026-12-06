# HAB-87 — Versioned schema migrations

Spring Boot 4.2.0 initializes the application database using Flyway at startup.
The Boot parent manages dependency versions: Flyway 12.11.0 and PostgreSQL JDBC
42.7.14. The JDBC starter provides datasource pooling; the Flyway starter provides
Boot integration; flyway-database-postgresql supplies PostgreSQL support.

## Study order and changed files

1. `pom.xml`: JDBC, Flyway starter, PostgreSQL Flyway module and JDBC driver.
2. `src/main/resources/application.yaml`: public-only Flyway configuration and safety flags.
3. `src/main/resources/application-local.yaml`: local datasource environment variables.
4. `src/main/resources/db/migration/V1__create_initial_schema.sql`: the six HAB-86 tables,
   in parent-before-child order, with exactly the agreed constraints.
5. `src/main/resources/db/migration/V2__add_indexes.sql`: plan, version-date and completion-date indexes.
6. `src/test/resources/application-test.yaml`: disables Flyway and datasource auto-configuration.
7. `src/test/java/com/habitflow/backend/HabitflowBackendApplicationTests.java`: selects the
   test profile and verifies the absence of DataSource and Flyway beans.
8. `src/test/java/com/habitflow/backend/config/ApplicationProfileTests.java`: verifies schema
   scope, safety flags and datasource environment substitution without opening connections.
9. `docs/database-migrations.md`: this guide and verification evidence.

The HAB-86 schema document remains the domain reference. Its practice script is independent
of migrations. Compose, dev/prod configuration, services and controllers are unchanged.

## Configuration and credentials

Use Java 21 and the existing PostgreSQL Compose service. Supply POSTGRES_PASSWORD to
Compose externally. The local application reads DB_USERNAME and DB_PASSWORD, both required,
and optionally DB_URL (default: jdbc:postgresql://localhost:5432/habitflow?currentSchema=public).
Configure these in your IDE environment or shell; never commit credentials.
Compose can read `.env`, but Spring Boot does not automatically export/read that file.

For the existing local container, this command passes its configured password directly to
the application environment without printing it or embedding it in a command argument:

```bash
DB_PASSWORD="$(docker compose exec -T postgres printenv POSTGRES_PASSWORD)" \
DB_USERNAME=habitflow SPRING_PROFILES_ACTIVE=local SERVER_PORT=0 \
JAVA_HOME="$(/usr/libexec/java_home -v 21)" ./mvnw -B spring-boot:run
```

This macOS command chooses an available server port. For normal local use omit SERVER_PORT=0
to retain port 8080. Use your platform's JDK selection on other systems. The container's
configured password must still match its persisted database role password; changing an
environment variable alone does not reset an existing PostgreSQL volume's credentials.

Dev/prod deployments provide SPRING_DATASOURCE_URL, SPRING_DATASOURCE_USERNAME and
SPRING_DATASOURCE_PASSWORD externally. Startup now requires a reachable configured database.
The test profile lives only in test resources; it is not packaged into the application.

## Migration ownership and safety

Flyway loads only classpath:db/migration and uses public for both managed schema and
flyway_schema_history. All migration table references explicitly name public.
create-schemas=false uses the existing public schema. clean-disabled=true prevents
Flyway clean; baseline-on-migrate=false refuses automatic adoption of existing objects;
validate-on-migrate=true verifies applied migration checksums. JDBC SQL initialization
is disabled so schema.sql/data.sql do not compete with Flyway.

V1 contains DDL only: no fixtures, practice validation, exercises or psql directives.
V2 adds only the three proposed indexes. Primary-key and unique-constraint indexes
already exist after V1. Flyway manages PostgreSQL migration transactions and history.
Mandatory schedules/versions, authorization, month boundaries and timeline coverage
remain future transactional application validations as described in HAB-86.

Do not edit a migration after it has been applied. Add V3 and later migrations for
future changes. On unexpected existing objects or checksum failures, investigate and
report the discrepancy; do not use clean, repair, baseline, or IF NOT EXISTS to hide it.
The public-only configuration is not a database privilege boundary: the local Compose
role has broader rights. Future deployment role hardening is a separate concern.

## Reproduce verification

Before a first startup, inspect public objects. An empty public schema is expected for
a fresh database; an existing history must match these migrations. Stop on untracked objects.

```bash
docker compose exec -T postgres psql -X -U habitflow -d habitflow -c \
"SELECT c.relname,c.relkind FROM pg_class c JOIN pg_namespace n ON n.oid=c.relnamespace WHERE n.nspname='public';"
```

Capture the practice schema and data fingerprint before and after both startups:

```bash
docker compose exec -T postgres pg_dump -U habitflow -d habitflow \
  -n habitflow_practice --no-owner --no-privileges \
  | sed '/^\\restrict /d; /^\\unrestrict /d' | shasum -a 256
```

Only generated psql restriction-token lines are removed. Avoid concurrent practice writes
during this comparison. Check the dump command succeeds as well as the hash command.

Start the application with the command above, then inspect:

```bash
docker compose exec -T postgres psql -X -U habitflow -d habitflow -c \
"SELECT version,checksum,installed_on,success FROM public.flyway_schema_history ORDER BY installed_rank;"
docker compose exec -T postgres psql -X -U habitflow -d habitflow -c \
"SELECT tablename FROM pg_tables WHERE schemaname='public'; SELECT indexname,indexdef FROM pg_indexes WHERE schemaname='public' AND indexname LIKE 'idx_%';"
```

Stop with Ctrl+C, start again, and repeat the history query. Expect two successful rows,
unchanged checksums and installation timestamps, and a log reporting no migration necessary.
Stop the verification application afterward; leave the PostgreSQL service running.

Database-independent checks:

```bash
JAVA_HOME="$(/usr/libexec/java_home -v 21)" ./mvnw -B clean test
JAVA_HOME="$(/usr/libexec/java_home -v 21)" ./mvnw -B dependency:tree '-Dincludes=org.flywaydb:*,org.postgresql:*,org.springframework.boot:spring-boot-starter-jdbc,org.springframework.boot:spring-boot-starter-flyway'
git diff --check
```

## Verification record — 2026-12-05

- Full suite: 32 tests passed without datasource credentials supplied to the test command.
- PostgreSQL 17.11: first startup applied V1 and V2 successfully to initially empty public.
- Public contains six domain tables plus flyway_schema_history and the three named V2 indexes.
- Second startup: public is at version 2, no migration necessary. Both history rows remained identical.
- V1 checksum: -1139994869; V2 checksum: 1228038275.
- Practice dump SHA-256 before and after:
  `8d9dedc2ea2278fbf63763b3897776cc4706b42ea99cbff33d5601e7d294796d`.
- Both temporary application processes stopped cleanly. No practice records were changed.

The HAB-87 verification above was a local Compose exercise. HAB-88 adds the isolated
automated tests below. Maven emitted non-blocking HTTP 401 metadata warnings for repositories
declared transitively by Flyway; dependency downloads from Central and application startup succeeded.

## Learning checkpoint

Why does restarting validate migrations without rerunning V1? What does the history checksum
protect? Why is IF NOT EXISTS unsuitable for concealing application schema drift? Why must
ordinary context tests exclude the datasource as well as disable Flyway?

## HAB-88 — Automated migration integration tests

The existing Boot 4.2.0 parent manages Testcontainers 2.0.5 and Surefire/Failsafe 3.6.1.
Test-scoped testcontainers-postgresql and testcontainers-junit-jupiter use those managed
versions. The suite uses plain JUnit, Flyway and JDBC rather than loading Spring datasource
configuration. Every connection comes directly from its PostgreSQLContainer instance.

Each test method receives a fresh postgres:17 container with random mapped ports, a
test-only database and credentials, no host volumes, and reuse disabled. JUnit stops it
after the method, including failure paths; Testcontainers also provides resource cleanup.
No connection is made to Compose, the development database or habitflow_practice.
The test-only password is a disposable fixture, not a development credential.

### Commands and execution separation

Use Java 21. Ordinary tests require no Docker or database credentials:

```bash
JAVA_HOME="$(/usr/libexec/java_home -v 21)" ./mvnw -B clean test
```

With a Docker-compatible runtime running and permission to pull postgres:17 and
Testcontainers helper images, explicitly run integration tests:

```bash
JAVA_HOME="$(/usr/libexec/java_home -v 21)" ./mvnw -B clean verify -Pintegration-tests
```

Surefire excludes *IT.java and runs the existing 32 tests. Only the integration-tests
Maven profile binds Failsafe's integration-test and verify goals. It includes *IT.java
and fails if no integration tests are found. Without the profile, even verify does not
start containers. An explicit integration run fails when Docker is unavailable; it does
not silently skip. Run verify, not just integration-test, so Failsafe reports failures.
Reports are in target/surefire-reports and target/failsafe-reports respectively.

### Scenarios

1. Fresh/repeated migration: apply the unchanged application V1/V2, verify six domain
   tables plus history, index names/tables/ordered columns, and two successful migration
   history entries. A new Flyway instance applies zero migrations and preserves complete
   history rows, including installation timestamps and checksums.
2. Checksum mismatch: apply an isolated test V1, then resolve its altered counterpart
   from another fixture location. Assert CHECKSUM_MISMATCH, rejected migration, unchanged
   history and the original table definition. Application migration files are never edited.
3. Transactional rollback: apply V1/V2, then a test V3 that creates a probe table, inserts
   a row and raises the deliberate exception (SQLSTATE P0001). Assert the table is absent,
   history has no V3 entry, existing domain tables remain and original migrations validate.

All fixture locations are outside db/migration. They are test resources and are not
packaged into the application JAR. Flyway clean, repair and baseline are never invoked.

### Failure investigation and safe recovery

1. Identify the exact database URL, schema, deployed artifact and failed migration version.
   Preserve logs and inspect schema history read-only. Confirm whether failure occurred
   during validation, connection, or SQL execution before changing anything.
2. For checksum mismatch, compare deployed files with the authoritative applied version.
   Restore an accidentally edited applied migration from source control. Intended schema
   changes belong in a new migration, not in a rewrite of successful history.
3. For transactional SQL failure, inspect whether PostgreSQL rolled back all statements
   and left the prior successful history intact. Correct an unapplied migration only after
   confirming it has not succeeded in any target environment; then retry on a temporary
   database before deployment. If it has already succeeded elsewhere, investigate deployment
   differences and prepare a reviewed reconciliation plan rather than editing it blindly.
4. For statements that cannot run transactionally, do not assume rollback. Inventory partial
   effects and data, preserve backups, and obtain a separately reviewed recovery plan.
5. Never use clean, repair, baseline, deletion of history rows, or IF NOT EXISTS to conceal
   unexpected objects or checksum errors. Do not reset development/practice data to fix tests.

### HAB-88 changed files in study order

1. pom.xml — adds managed test dependencies and explicit Surefire/Failsafe separation.
2. src/test/resources/db/migration-tests/checksum/original/V1__checksum_probe.sql — establishes a checksum fixture.
3. src/test/resources/db/migration-tests/checksum/changed/V1__checksum_probe.sql — changes the same identity to demonstrate validation failure.
4. src/test/resources/db/migration-tests/rollback/V3__transactional_failure.sql — demonstrates atomic rollback after DDL and an insert.
5. src/test/java/com/habitflow/backend/config/DatabaseMigrationIT.java — ties containers, Flyway and JDBC assertions together.
6. docs/database-migrations.md — execution, investigation, recovery and learning guide.

### Verification record — 2026-12-06

The ordinary test command passed 32 tests without starting Testcontainers. The opt-in
verify command passed the same 32 tests and all three integration tests, with zero skips.
Three separate PostgreSQL 17.11 containers were used. The real V1/V2 files remained
unchanged; no development or practice database connections were made by these tests.

These tests verify Flyway/schema behavior, not full Spring application startup or every
domain constraint. The postgres:17 tag follows PostgreSQL 17 patch updates. Container image
downloads require network access when images are not already cached.

Learning checkpoint: Why can a second migrate call succeed without executing SQL migrations?
Why does a checksum mismatch require investigation instead of changing history? Why is a
failed transactional V3 absent from PostgreSQL history? Why does mvn test work without Docker
while the explicitly selected integration suite must fail if Docker is unavailable?
