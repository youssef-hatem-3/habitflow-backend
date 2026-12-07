package com.habitflow.backend.common;

import com.habitflow.backend.habit.InvalidProgressCountsException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class ApiExceptionHandler {

	@ExceptionHandler(InvalidProgressCountsException.class)
	public ProblemDetail handleInvalidProgressCounts(InvalidProgressCountsException exception) {
		return badRequest(exception.getMessage());
	}

	@ExceptionHandler(MissingServletRequestParameterException.class)
	public ProblemDetail handleMissingParameter(MissingServletRequestParameterException exception) {
		return badRequest("Required query parameter '" + exception.getParameterName() + "' is missing");
	}

	@ExceptionHandler(MethodArgumentTypeMismatchException.class)
	public ProblemDetail handleTypeMismatch(MethodArgumentTypeMismatchException exception) {
		var requiredType = exception.getRequiredType();
		var detail = requiredType == int.class || requiredType == Integer.class
				? "Query parameter '" + exception.getName() + "' must be an integer"
				: "Query parameter '" + exception.getName() + "' has an invalid value";
		return badRequest(detail);
	}

	private ProblemDetail badRequest(String detail) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detail);
	}
}
