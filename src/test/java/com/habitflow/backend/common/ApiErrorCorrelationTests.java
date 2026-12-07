package com.habitflow.backend.common;

import com.habitflow.backend.habit.HabitProgressCalculator;
import com.habitflow.backend.habit.HabitProgressService;
import com.habitflow.backend.habit.controller.HabitProgressController;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(HabitProgressController.class)
@Import({HabitProgressService.class, HabitProgressCalculator.class, ApiErrorCorrelationTests.ErrorProbeController.class})
@ExtendWith(OutputCaptureExtension.class)
class ApiErrorCorrelationTests {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void correlatesExistingBadRequestAndGeneratesNewIdPerRequest() throws Exception {
		var first = mockMvc.perform(get("/api/habits/progress?completed=5&total=4")
				.header(RequestCorrelationFilter.HEADER, "client-supplied"))
				.andExpect(status().isBadRequest())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.status").value(400))
				.andReturn();
		var id = first.getResponse().getHeader(RequestCorrelationFilter.HEADER);
		assertThat(id).isNotEqualTo("client-supplied");
		assertThat(UUID.fromString(id)).isNotNull();
		assertThat(first.getResponse().getContentAsString()).contains("\"correlationId\":\"" + id + "\"");

		var second = mockMvc.perform(get("/api/habits/progress?completed=3&total=4"))
				.andExpect(status().isOk()).andReturn();
		assertThat(second.getResponse().getHeader(RequestCorrelationFilter.HEADER)).isNotEqualTo(id);
	}

	@Test
	void mapsDomainErrorsToCorrelatedProblemDetails() throws Exception {
		assertThat(assertCorrelatedError("/test/errors/not-found", 404, "Not Found")
				.getResponse().getContentAsString()).contains("Resource not found")
				.doesNotContain("private-secret");
		assertThat(assertCorrelatedError("/test/errors/conflict", 409, "Conflict")
				.getResponse().getContentAsString()).contains("Resource conflict")
				.doesNotContain("private-secret");
	}

	@Test
	void hidesUnexpectedExceptionDetails() throws Exception {
		var result = assertCorrelatedError("/test/errors/unexpected", 500, "Internal Server Error");
		assertThat(result.getResponse().getContentAsString())
				.doesNotContain("private-secret", "RuntimeException", "stackTrace", "at com.habitflow");
	}

	@Test
	void logsOnlySafeRequestMetadata(CapturedOutput output) throws Exception {
		mockMvc.perform(get("/api/habits/progress?completed=3&total=4&secret=TOP_SECRET")
				.header("Authorization", "Bearer SECRET_TOKEN"))
				.andExpect(status().isOk());
		assertThat(output.getOut()).contains("request completed correlationId=", "method=GET", "status=200",
				"durationMs=");
		assertThat(output.getOut()).doesNotContain("TOP_SECRET", "SECRET_TOKEN", "Authorization");
	}

	private org.springframework.test.web.servlet.MvcResult assertCorrelatedError(String path, int status,
			String title) throws Exception {
		var result = mockMvc.perform(get(path))
				.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().is(status))
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.status").value(status))
				.andExpect(jsonPath("$.title").value(title))
				.andReturn();
		var id = result.getResponse().getHeader(RequestCorrelationFilter.HEADER);
		assertThat(UUID.fromString(id)).isNotNull();
		assertThat(result.getResponse().getContentAsString()).contains("\"correlationId\":\"" + id + "\"");
		return result;
	}

	@RestController
	static class ErrorProbeController {
		@GetMapping("/test/errors/not-found")
		void notFound() { throw new ResourceNotFoundException("private-secret"); }

		@GetMapping("/test/errors/conflict")
		void conflict() { throw new ResourceConflictException("private-secret"); }

		@GetMapping("/test/errors/unexpected")
		void unexpected() { throw new IllegalStateException("private-secret"); }
	}
}
