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

Migration verification is a real local Compose exercise, not an automatic database integration
test in the Maven suite. Maven emitted non-blocking HTTP 401 metadata warnings for repositories
declared transitively by Flyway; dependency downloads from Central and application startup succeeded.

## Learning checkpoint

Why does restarting validate migrations without rerunning V1? What does the history checksum
protect? Why is IF NOT EXISTS unsuitable for concealing application schema drift? Why must
ordinary context tests exclude the datasource as well as disable Flyway?
