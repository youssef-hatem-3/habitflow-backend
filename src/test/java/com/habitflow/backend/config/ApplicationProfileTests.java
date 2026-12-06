package com.habitflow.backend.config;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.SystemEnvironmentPropertySource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApplicationProfileTests {

	private ApplicationContextRunner runner(Map<String, Object> environmentVariables) {
		return new ApplicationContextRunner().withInitializer(context -> {
			var environment = context.getEnvironment();
			// Isolate these tests from profiles and overrides in the developer's shell.
			environment.getPropertySources().remove("systemEnvironment");
			environment.getPropertySources().remove("systemProperties");
			environment.getPropertySources().addFirst(
					new SystemEnvironmentPropertySource("testEnvironment", environmentVariables));
			new ConfigDataApplicationContextInitializer().initialize(context);
		});
	}

	@Test
	void loadsSharedDefaultsWithoutActivatingAProfile() {
		runner(Map.of()).run(context -> {
			assertNull(context.getStartupFailure());
			var environment = context.getEnvironment();
			assertEquals("habitflow-backend", environment.getProperty("spring.application.name"));
			assertEquals(8080, environment.getProperty("server.port", Integer.class));
			assertEquals(0, environment.getActiveProfiles().length);
		});
	}

	@Test
	void restrictsMigrationsToPublicWithSafetyChecks() {
		runner(Map.of()).run(context -> {
			var environment = context.getEnvironment();
			assertEquals("public", environment.getProperty("spring.flyway.schemas"));
			assertEquals("public", environment.getProperty("spring.flyway.default-schema"));
			assertEquals("classpath:db/migration", environment.getProperty("spring.flyway.locations"));
			assertEquals("false", environment.getProperty("spring.flyway.create-schemas"));
			assertEquals("true", environment.getProperty("spring.flyway.clean-disabled"));
			assertEquals("false", environment.getProperty("spring.flyway.baseline-on-migrate"));
			assertEquals("true", environment.getProperty("spring.flyway.validate-on-migrate"));
			assertEquals("never", environment.getProperty("spring.sql.init.mode"));
            assertEquals("validate", environment.getProperty("spring.jpa.hibernate.ddl-auto"));
            assertEquals("false", environment.getProperty("spring.jpa.open-in-view"));
		});
	}

	@Test
	void resolvesLocalDatasourceEnvironmentVariables() {
		runner(Map.of("SPRING_PROFILES_ACTIVE", "local", "DB_URL", "jdbc:postgresql://example.invalid/test",
				"DB_USERNAME", "test-user", "DB_PASSWORD", "test-only-placeholder")).run(context -> {
			var environment = context.getEnvironment();
			assertEquals("jdbc:postgresql://example.invalid/test", environment.getProperty("spring.datasource.url"));
			assertEquals("test-user", environment.getProperty("spring.datasource.username"));
			assertEquals("test-only-placeholder", environment.getProperty("spring.datasource.password"));
		});
	}

	@ParameterizedTest
	@CsvSource({"local, 8080, DEBUG", "dev, 8081, DEBUG", "prod, 8080, INFO"})
	void loadsSelectedProfile(String profile, int port, String loggingLevel) {
		runner(Map.of("SPRING_PROFILES_ACTIVE", profile)).run(context -> {
			assertNull(context.getStartupFailure());
			var environment = context.getEnvironment();
			assertTrue(environment.matchesProfiles(profile));
			assertEquals("habitflow-backend", environment.getProperty("spring.application.name"));
			assertEquals(port, environment.getProperty("server.port", Integer.class));
			assertEquals(loggingLevel, environment.getProperty("logging.level.com.habitflow.backend"));
			if (profile.equals("prod")) {
				assertEquals("INFO", environment.getProperty("logging.level.root"));
			}
		});
	}

	@Test
	void environmentVariablesOverrideProfileValues() {
		runner(Map.of("SPRING_PROFILES_ACTIVE", "prod", "SERVER_PORT", "9090",
				"LOGGING_LEVEL_ROOT", "WARN", "LOGGING_LEVEL_COM_HABITFLOW_BACKEND", "ERROR"))
				.run(context -> {
					assertNull(context.getStartupFailure());
					var environment = context.getEnvironment();
					assertEquals(9090, environment.getProperty("server.port", Integer.class));
					assertEquals("WARN", environment.getProperty("logging.level.root"));
					assertEquals("ERROR", environment.getProperty("logging.level.com.habitflow.backend"));
				});
	}

}
