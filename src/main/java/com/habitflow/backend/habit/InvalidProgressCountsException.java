package com.habitflow.backend.habit;

public class InvalidProgressCountsException extends IllegalArgumentException {

	public InvalidProgressCountsException(String message) {
		super(message);
	}
}
