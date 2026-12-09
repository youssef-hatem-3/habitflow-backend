package com.habitflow.backend;

import com.habitflow.backend.habit.HabitProgressService;
import com.habitflow.backend.onboarding.OnboardingService;
import com.habitflow.backend.onboarding.EntryStateService;
import com.habitflow.backend.user.AuthenticatedUserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.flywaydb.core.Flyway;
import javax.sql.DataSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(properties = "server.port=0")
@ActiveProfiles("test")
class HabitflowBackendApplicationTests {

	@MockitoBean
	private AuthenticatedUserService authenticatedUserService;

	@MockitoBean
	private OnboardingService onboardingService;

	@MockitoBean
	private EntryStateService entryStateService;

	private final HabitProgressService progressService;

	@Autowired
	HabitflowBackendApplicationTests(HabitProgressService progressService) {
		this.progressService = progressService;
	}

	@Test
	void contextLoads() {
	}

	@Test
	void excludesDatabaseInfrastructure(@Autowired ApplicationContext context) {
		assertTrue(context.getBeansOfType(DataSource.class).isEmpty());
        assertTrue(context.getBeansOfType(jakarta.persistence.EntityManagerFactory.class).isEmpty());
        assertTrue(context.getBeansOfType(org.springframework.data.repository.Repository.class).isEmpty());
		assertTrue(context.getBeansOfType(Flyway.class).isEmpty());
	}

	@Test
	void appliesTestPropertyOverride(@Autowired Environment environment) {
		assertEquals(0, environment.getProperty("server.port", Integer.class));
	}

	@Test
	void discoversAndWiresHabitProgressService() {
		assertEquals(75.0, progressService.summarize(3, 4).completionPercentage(), 0.000001);
	}

}
