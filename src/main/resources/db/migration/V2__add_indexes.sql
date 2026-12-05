CREATE INDEX idx_habits_plan_id ON public.habits (plan_id);
CREATE INDEX idx_habit_definition_versions_habit_effective_from
    ON public.habit_definition_versions (habit_id, effective_from);
CREATE INDEX idx_daily_completions_date_habit
    ON public.daily_completions (completion_date, habit_id);
