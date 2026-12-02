package com.habitflow.backend.habit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class HabitProgressServiceTests {

	private final HabitProgressService service = new HabitProgressService(new HabitProgressCalculator());

	@Test
	void summarizesPartialCompletion() {
		var summary = service.summarize(3, 4);

		assertEquals(3, summary.completedHabits());
		assertEquals(4, summary.totalHabits());
		assertEquals(75.0, summary.completionPercentage(), 0.000001);
	}

	@ParameterizedTest
	@CsvSource({"0, 4, 0.0", "4, 4, 100.0", "1, 3, 33.333333333333336"})
	void calculatesBoundaryAndFractionalPercentages(int completed, int total, double expected) {
		assertEquals(expected, service.summarize(completed, total).completionPercentage(), 0.000001);
	}

	@ParameterizedTest
	@CsvSource({"-1, 4", "5, 4", "0, 0", "0, -1"})
	void rejectsInvalidCounts(int completed, int total) {
		assertThrows(IllegalArgumentException.class, () -> service.summarize(completed, total));
	}

}
