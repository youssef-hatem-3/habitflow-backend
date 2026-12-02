package com.habitflow.backend.habit.controller;

import com.habitflow.backend.habit.HabitProgressService;
import com.habitflow.backend.habit.dto.HabitProgressResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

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

	@ExceptionHandler(IllegalArgumentException.class)
	public ProblemDetail handleInvalidCounts(Exception exception) throws Exception {
		// Spring can match this handler through a conversion exception's cause.
		// Let MVC's standard resolver handle parameter conversion failures.
		if (exception instanceof MethodArgumentTypeMismatchException) {
			throw exception;
		}
		return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, exception.getMessage());
	}

}
