package com.habitflow.backend.habit;

import org.springframework.stereotype.Component;

@Component
public class HabitProgressCalculator {

	public double calculate(int completedHabits, int totalHabits) {
		return 100.0 * completedHabits / totalHabits;
	}

}
