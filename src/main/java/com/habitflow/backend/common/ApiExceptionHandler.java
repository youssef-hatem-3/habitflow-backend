package com.habitflow.backend.common;

import com.habitflow.backend.habit.InvalidProgressCountsException;
import org.slf4j.MDC;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.ErrorResponse;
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

	@ExceptionHandler(ResourceNotFoundException.class)
	public ProblemDetail handleNotFound(ResourceNotFoundException exception) {
		return problem(HttpStatus.NOT_FOUND, "Resource not found");
	}

	@ExceptionHandler(ResourceConflictException.class)
	public ProblemDetail handleConflict(ResourceConflictException exception) {
		return problem(HttpStatus.CONFLICT, "Resource conflict");
	}

	@ExceptionHandler(Exception.class)
	public ProblemDetail handleUnexpected(Exception exception) {
		if (exception instanceof AuthenticationException authenticationException) {
			throw authenticationException;
		}
		if (exception instanceof AccessDeniedException accessDeniedException) {
			throw accessDeniedException;
		}
		if (exception instanceof ErrorResponse errorResponse) {
			return problem(errorResponse.getStatusCode(), "Request could not be completed");
		}
		return problem(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred");
	}

	private ProblemDetail badRequest(String detail) {
		return problem(HttpStatus.BAD_REQUEST, detail);
	}

	private ProblemDetail problem(org.springframework.http.HttpStatusCode status, String detail) {
		var problem = ProblemDetail.forStatusAndDetail(status, detail);
		var correlationId = MDC.get(RequestCorrelationFilter.MDC_KEY);
		if (correlationId != null) {
			problem.setProperty("correlationId", correlationId);
		}
		return problem;
	}
}
