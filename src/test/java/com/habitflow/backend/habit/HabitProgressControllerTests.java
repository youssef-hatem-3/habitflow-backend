package com.habitflow.backend.habit;

import com.habitflow.backend.habit.controller.HabitProgressController;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.closeTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(HabitProgressController.class)
@Import({HabitProgressService.class, HabitProgressCalculator.class})
class HabitProgressControllerTests {

	private final MockMvc mockMvc;

	@Autowired
	HabitProgressControllerTests(MockMvc mockMvc) {
		this.mockMvc = mockMvc;
	}

	@ParameterizedTest
	@CsvSource({"3, 4, 75.0", "0, 4, 0.0", "4, 4, 100.0", "1, 3, 33.333333333333336"})
	void returnsTypedProgressAsJson(int completed, int total, double percentage) throws Exception {
		mockMvc.perform(get("/api/habits/progress")
				.param("completed", String.valueOf(completed)).param("total", String.valueOf(total)))
				.andExpect(status().isOk())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.completedHabits").value(completed))
				.andExpect(jsonPath("$.totalHabits").value(total))
				.andExpect(jsonPath("$.completionPercentage").value(closeTo(percentage, 0.000001)));
	}

	@ParameterizedTest
	@CsvSource({
			"-1, 4, Completed habits must be between zero and total habits",
			"5, 4, Completed habits must be between zero and total habits",
			"0, 0, Total habits must be greater than zero",
			"0, -1, Total habits must be greater than zero"
	})
	void rejectsInvalidCountsWithProblemDetail(int completed, int total, String detail) throws Exception {
		mockMvc.perform(get("/api/habits/progress")
				.param("completed", String.valueOf(completed)).param("total", String.valueOf(total)))
				.andExpect(status().isBadRequest())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.title").value("Bad Request"))
				.andExpect(jsonPath("$.detail").value(detail));
	}

	@ParameterizedTest
	@CsvSource({
			"'', Required query parameter 'completed' is missing",
			"?completed=3, Required query parameter 'total' is missing",
			"?total=4, Required query parameter 'completed' is missing",
			"?completed=abc&total=4, Query parameter 'completed' must be an integer",
			"?completed=3&total=abc, Query parameter 'total' must be an integer"
	})
	void rejectsMissingOrNonintegerParameters(String query, String detail) throws Exception {
		mockMvc.perform(get("/api/habits/progress" + query))
				.andExpect(status().isBadRequest())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.title").value("Bad Request"))
				.andExpect(jsonPath("$.detail").value(detail));
	}

}
