package com.habitflow.backend.habit.dto;

public record HabitProgressResponse(int completedHabits, int totalHabits, double completionPercentage) {
}
