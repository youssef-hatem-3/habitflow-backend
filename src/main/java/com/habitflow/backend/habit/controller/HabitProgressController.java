package com.habitflow.backend.habit.controller;

import com.habitflow.backend.habit.HabitProgressService;
import com.habitflow.backend.habit.dto.HabitProgressResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/habits/progress")
public class HabitProgressController {

	private final HabitProgressService progressService;

	public HabitProgressController(HabitProgressService progressService) {
		this.progressService = progressService;
	}

	@GetMapping
	public HabitProgressResponse summarize(@RequestParam("completed") int completed,
			@RequestParam("total") int total) {
		var summary = progressService.summarize(completed, total);
		return new HabitProgressResponse(summary.completedHabits(), summary.totalHabits(),
				summary.completionPercentage());
	}

}
