package com.habitflow.backend.habit;

import org.springframework.stereotype.Service;

@Service
public class HabitProgressService {

	private final HabitProgressCalculator calculator;

	public HabitProgressService(HabitProgressCalculator calculator) {
		this.calculator = calculator;
	}

	public ProgressSummary summarize(int completedHabits, int totalHabits) {
		if (totalHabits <= 0) {
			throw new InvalidProgressCountsException("Total habits must be greater than zero");
		}
		if (completedHabits < 0 || completedHabits > totalHabits) {
			throw new InvalidProgressCountsException("Completed habits must be between zero and total habits");
		}
		return new ProgressSummary(completedHabits, totalHabits,
				calculator.calculate(completedHabits, totalHabits));
	}

	public record ProgressSummary(int completedHabits, int totalHabits, double completionPercentage) {
	}

}
