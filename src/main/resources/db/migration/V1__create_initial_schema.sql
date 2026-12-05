CREATE TABLE public.users (
    id UUID PRIMARY KEY,
    auth_subject TEXT NOT NULL UNIQUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE public.monthly_plans (
    id TEXT PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES public.users(id),
    year INTEGER NOT NULL CHECK (year BETWEEN 1 AND 9999),
    month SMALLINT NOT NULL CHECK (month BETWEEN 1 AND 12),
    UNIQUE (user_id, year, month)
);

CREATE TABLE public.habits (
    id TEXT PRIMARY KEY,
    plan_id TEXT NOT NULL REFERENCES public.monthly_plans(id),
    created_at DATE NOT NULL,
    archived_at DATE
);

CREATE TABLE public.schedules (
    id TEXT PRIMARY KEY,
    habit_id TEXT NOT NULL UNIQUE REFERENCES public.habits(id),
    recurrence TEXT NOT NULL CHECK (recurrence = 'daily'),
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    CHECK (start_date <= end_date)
);

CREATE TABLE public.habit_definition_versions (
    id TEXT PRIMARY KEY,
    habit_id TEXT NOT NULL REFERENCES public.habits(id),
    name TEXT NOT NULL CHECK (name <> ''),
    effective_from DATE NOT NULL,
    effective_to DATE,
    CHECK (effective_to IS NULL OR effective_to >= effective_from)
);

CREATE TABLE public.daily_completions (
    habit_id TEXT NOT NULL REFERENCES public.habits(id),
    completion_date DATE NOT NULL,
    completed_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (habit_id, completion_date)
);
