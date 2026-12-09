package com.habitflow.backend.config;

import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
class DatabaseMigrationIT {

	// Instance field: a fresh database for each method. No Compose or application configuration.
	@Container
	final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17")
			.withDatabaseName("migration_tests").withUsername("migration_test")
			.withPassword("container-only-test-password").withReuse(false);

	private Flyway flyway(String... locations) {
		return Flyway.configure().dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
				.locations(locations).schemas("public").defaultSchema("public")
				.createSchemas(false).cleanDisabled(true).baselineOnMigrate(false)
				.validateOnMigrate(true).load();
	}

	private List<List<String>> query(String sql) throws SQLException {
		try (var connection = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
				var statement = connection.createStatement(); var rows = statement.executeQuery(sql)) {
			var result = new ArrayList<List<String>>();
			while (rows.next()) {
				var row = new ArrayList<String>();
				for (int column = 1; column <= rows.getMetaData().getColumnCount(); column++) {
					row.add(rows.getString(column));
				}
				result.add(row);
			}
			return result;
		}
	}

	private List<List<String>> history() throws SQLException {
		return query("SELECT * FROM public.flyway_schema_history ORDER BY installed_rank");
	}

	private void assertDomainTables() throws SQLException {
		assertEquals(List.of(List.of("daily_completions"), List.of("flyway_schema_history"),
				List.of("habit_definition_versions"), List.of("habits"), List.of("monthly_plans"),
				List.of("schedules"), List.of("users")),
				query("SELECT tablename FROM pg_tables WHERE schemaname='public' ORDER BY tablename"));
	}

	@Test
	void freshMigrationsCreateSchemaAndRepeatedExecutionPreservesHistory() throws SQLException {
		assertTrue(query("SELECT tablename FROM pg_tables WHERE schemaname='public'").isEmpty());
		assertEquals(3, flyway("classpath:db/migration").migrate().migrationsExecuted);
		assertDomainTables();
		assertEquals(List.of(List.of("false", "NO")), query("""
			SELECT column_default, is_nullable
			FROM information_schema.columns
			WHERE table_schema='public' AND table_name='users' AND column_name='onboarding_completed'
			"""));
		assertEquals(List.of(
				List.of("idx_daily_completions_date_habit", "daily_completions", "completion_date,habit_id"),
				List.of("idx_habit_definition_versions_habit_effective_from", "habit_definition_versions", "habit_id,effective_from"),
				List.of("idx_habits_plan_id", "habits", "plan_id")), query("""
				SELECT idx.relname, tbl.relname,
				       string_agg(att.attname, ',' ORDER BY key.ordinality)
				FROM pg_index i JOIN pg_class idx ON idx.oid=i.indexrelid
				JOIN pg_class tbl ON tbl.oid=i.indrelid
				JOIN pg_namespace ns ON ns.oid=tbl.relnamespace
				CROSS JOIN LATERAL unnest(i.indkey) WITH ORDINALITY AS key(attnum, ordinality)
				JOIN pg_attribute att ON att.attrelid=tbl.oid AND att.attnum=key.attnum
				WHERE ns.nspname='public' AND idx.relname LIKE 'idx_%'
				GROUP BY idx.relname,tbl.relname ORDER BY idx.relname
				"""));
		assertEquals(List.of(List.of("1", "V1__create_initial_schema.sql", "t", "t"),
				List.of("2", "V2__add_indexes.sql", "t", "t"),
				List.of("3", "V3__add_onboarding_completed.sql", "t", "t")), query("""
				SELECT version,script,success,checksum IS NOT NULL
				FROM public.flyway_schema_history ORDER BY installed_rank
				"""));
		var before = history();
		var restarted = flyway("classpath:db/migration");
		assertEquals(0, restarted.migrate().migrationsExecuted);
		assertTrue(restarted.validateWithResult().validationSuccessful);
		assertEquals(before, history());
	}

	@Test
	void changedChecksumIsRejectedWithoutChangingSchemaOrHistory() throws SQLException {
		flyway("classpath:db/migration-tests/checksum/original").migrate();
		var before = history();
		var changed = flyway("classpath:db/migration-tests/checksum/changed");
		var validation = changed.validateWithResult();
		assertFalse(validation.validationSuccessful);
		assertTrue(validation.invalidMigrations.stream().anyMatch(m -> m.version.equals("1")
				&& m.errorDetails.errorCode.toString().equals("CHECKSUM_MISMATCH")));
		assertThrows(FlywayException.class, changed::migrate);
		assertEquals(before, history());
		assertEquals(List.of(List.of("id")), query("""
				SELECT column_name FROM information_schema.columns
				WHERE table_schema='public' AND table_name='checksum_probe' ORDER BY ordinal_position
				"""));
	}

	@Test
	void failedTransactionalMigrationRollsBackDdlAndPreservesAppliedHistory() throws SQLException {
		flyway("classpath:db/migration").migrate();
		var before = history();
		var failure = assertThrows(FlywayException.class,
				() -> flyway("classpath:db/migration", "classpath:db/migration-tests/rollback").migrate());
		Throwable root = failure;
		while (root.getCause() != null) root = root.getCause();
		assertInstanceOf(SQLException.class, root);
		assertEquals("P0001", ((SQLException) root).getSQLState());
		assertTrue(root.getMessage().contains("HAB-88 intentional transactional failure"));
		assertEquals(List.of(Arrays.asList((String) null)), query("SELECT to_regclass('public.rollback_probe')::text"));
		assertDomainTables();
		assertEquals(before, history());
		assertTrue(flyway("classpath:db/migration").validateWithResult().validationSuccessful);
	}
}
