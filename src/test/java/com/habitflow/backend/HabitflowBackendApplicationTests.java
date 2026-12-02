package com.habitflow.backend;

import com.habitflow.backend.habit.HabitProgressService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(properties = "server.port=0")
class HabitflowBackendApplicationTests {

	private final HabitProgressService progressService;

	@Autowired
	HabitflowBackendApplicationTests(HabitProgressService progressService) {
		this.progressService = progressService;
	}

	@Test
	void contextLoads() {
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
