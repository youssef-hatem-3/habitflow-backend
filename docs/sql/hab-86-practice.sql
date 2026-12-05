-- HAB-86. Prerequisite: existing PostgreSQL 17 Compose service, schema creation rights.
-- From repository root (Compose must have POSTGRES_PASSWORD available):
-- docker compose exec -T postgres psql -X -U habitflow -d habitflow -v ON_ERROR_STOP=1 < docs/sql/hab-86-practice.sql
-- Additive only. No reset/delete. Incompatible definitions or fixtures abort and roll back.
\set ON_ERROR_STOP on
BEGIN;
SET LOCAL search_path = habitflow_practice, pg_catalog;
CREATE SCHEMA IF NOT EXISTS habitflow_practice;

CREATE TABLE IF NOT EXISTS habitflow_practice.users (
    id UUID PRIMARY KEY,
    auth_subject TEXT NOT NULL UNIQUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS habitflow_practice.monthly_plans (
    id TEXT PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES habitflow_practice.users(id),
    year INTEGER NOT NULL CHECK (year BETWEEN 1 AND 9999),
    month SMALLINT NOT NULL CHECK (month BETWEEN 1 AND 12),
    UNIQUE (user_id,
    year,
    month)
);

CREATE TABLE IF NOT EXISTS habitflow_practice.habits (
    id TEXT PRIMARY KEY,
    plan_id TEXT NOT NULL REFERENCES habitflow_practice.monthly_plans(id),
    created_at DATE NOT NULL,
    archived_at DATE
);

CREATE TABLE IF NOT EXISTS habitflow_practice.schedules (
    id TEXT PRIMARY KEY,
    habit_id TEXT NOT NULL UNIQUE REFERENCES habitflow_practice.habits(id),
    recurrence TEXT NOT NULL CHECK (recurrence = 'daily'),
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    CHECK (start_date <= end_date)
);

CREATE TABLE IF NOT EXISTS habitflow_practice.habit_definition_versions (
    id TEXT PRIMARY KEY,
    habit_id TEXT NOT NULL REFERENCES habitflow_practice.habits(id),
    name TEXT NOT NULL CHECK (name <> ''),
    effective_from DATE NOT NULL,
    effective_to DATE,
    CHECK (effective_to IS NULL OR effective_to >= effective_from)
);

CREATE TABLE IF NOT EXISTS habitflow_practice.daily_completions (
    habit_id TEXT NOT NULL REFERENCES habitflow_practice.habits(id),
    completion_date DATE NOT NULL,
    completed_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (habit_id,
    completion_date)
);

-- Compare readable catalog signatures; names of constraints are intentionally irrelevant.
-- Strict textual CHECK comparison may reject an equivalent alternative definition.
DO $$
DECLARE
    expected RECORD;
    actual TEXT;
BEGIN
    SELECT string_agg(a.attname || ':' || format_type(a.atttypid,a.atttypmod) || ':' || a.attnotnull::text || ':' || COALESCE(pg_get_expr(d.adbin,d.adrelid),''), '|' ORDER BY a.attnum)
    INTO actual FROM pg_attribute a LEFT JOIN pg_attrdef d ON d.adrelid=a.attrelid AND d.adnum=a.attnum
    WHERE a.attrelid='habitflow_practice.users'::regclass AND a.attnum>0 AND NOT a.attisdropped;
    IF actual IS DISTINCT FROM 'id:uuid:true:|auth_subject:text:true:|created_at:timestamp with time zone:true:now()' THEN RAISE EXCEPTION 'Incompatible columns/defaults: users: %', actual; END IF;
    SELECT string_agg(a.attname || ':' || format_type(a.atttypid,a.atttypmod) || ':' || a.attnotnull::text || ':' || COALESCE(pg_get_expr(d.adbin,d.adrelid),''), '|' ORDER BY a.attnum)
    INTO actual FROM pg_attribute a LEFT JOIN pg_attrdef d ON d.adrelid=a.attrelid AND d.adnum=a.attnum
    WHERE a.attrelid='habitflow_practice.monthly_plans'::regclass AND a.attnum>0 AND NOT a.attisdropped;
    IF actual IS DISTINCT FROM 'id:text:true:|user_id:uuid:true:|year:integer:true:|month:smallint:true:' THEN RAISE EXCEPTION 'Incompatible columns/defaults: monthly_plans: %', actual; END IF;
    SELECT string_agg(a.attname || ':' || format_type(a.atttypid,a.atttypmod) || ':' || a.attnotnull::text || ':' || COALESCE(pg_get_expr(d.adbin,d.adrelid),''), '|' ORDER BY a.attnum)
    INTO actual FROM pg_attribute a LEFT JOIN pg_attrdef d ON d.adrelid=a.attrelid AND d.adnum=a.attnum
    WHERE a.attrelid='habitflow_practice.habits'::regclass AND a.attnum>0 AND NOT a.attisdropped;
    IF actual IS DISTINCT FROM 'id:text:true:|plan_id:text:true:|created_at:date:true:|archived_at:date:false:' THEN RAISE EXCEPTION 'Incompatible columns/defaults: habits: %', actual; END IF;
    SELECT string_agg(a.attname || ':' || format_type(a.atttypid,a.atttypmod) || ':' || a.attnotnull::text || ':' || COALESCE(pg_get_expr(d.adbin,d.adrelid),''), '|' ORDER BY a.attnum)
    INTO actual FROM pg_attribute a LEFT JOIN pg_attrdef d ON d.adrelid=a.attrelid AND d.adnum=a.attnum
    WHERE a.attrelid='habitflow_practice.schedules'::regclass AND a.attnum>0 AND NOT a.attisdropped;
    IF actual IS DISTINCT FROM 'id:text:true:|habit_id:text:true:|recurrence:text:true:|start_date:date:true:|end_date:date:true:' THEN RAISE EXCEPTION 'Incompatible columns/defaults: schedules: %', actual; END IF;
    SELECT string_agg(a.attname || ':' || format_type(a.atttypid,a.atttypmod) || ':' || a.attnotnull::text || ':' || COALESCE(pg_get_expr(d.adbin,d.adrelid),''), '|' ORDER BY a.attnum)
    INTO actual FROM pg_attribute a LEFT JOIN pg_attrdef d ON d.adrelid=a.attrelid AND d.adnum=a.attnum
    WHERE a.attrelid='habitflow_practice.habit_definition_versions'::regclass AND a.attnum>0 AND NOT a.attisdropped;
    IF actual IS DISTINCT FROM 'id:text:true:|habit_id:text:true:|name:text:true:|effective_from:date:true:|effective_to:date:false:' THEN RAISE EXCEPTION 'Incompatible columns/defaults: habit_definition_versions: %', actual; END IF;
    SELECT string_agg(a.attname || ':' || format_type(a.atttypid,a.atttypmod) || ':' || a.attnotnull::text || ':' || COALESCE(pg_get_expr(d.adbin,d.adrelid),''), '|' ORDER BY a.attnum)
    INTO actual FROM pg_attribute a LEFT JOIN pg_attrdef d ON d.adrelid=a.attrelid AND d.adnum=a.attnum
    WHERE a.attrelid='habitflow_practice.daily_completions'::regclass AND a.attnum>0 AND NOT a.attisdropped;
    IF actual IS DISTINCT FROM 'habit_id:text:true:|completion_date:date:true:|completed_at:timestamp with time zone:true:' THEN RAISE EXCEPTION 'Incompatible columns/defaults: daily_completions: %', actual; END IF;
    SELECT string_agg(pg_get_constraintdef(oid), '|' ORDER BY pg_get_constraintdef(oid)) INTO actual FROM pg_constraint WHERE conrelid='habitflow_practice.users'::regclass AND contype IN ('p','u','f','c') AND convalidated;
    IF actual IS DISTINCT FROM 'PRIMARY KEY (id)|UNIQUE (auth_subject)' THEN RAISE EXCEPTION 'Incompatible constraints: users: %',actual; END IF;
    SELECT string_agg(pg_get_constraintdef(oid), '|' ORDER BY pg_get_constraintdef(oid)) INTO actual FROM pg_constraint WHERE conrelid='habitflow_practice.monthly_plans'::regclass AND contype IN ('p','u','f','c') AND convalidated;
    IF actual IS DISTINCT FROM 'CHECK (((month >= 1) AND (month <= 12)))|CHECK (((year >= 1) AND (year <= 9999)))|FOREIGN KEY (user_id) REFERENCES users(id)|PRIMARY KEY (id)|UNIQUE (user_id, year, month)' THEN RAISE EXCEPTION 'Incompatible constraints: monthly_plans: %',actual; END IF;
    SELECT string_agg(pg_get_constraintdef(oid), '|' ORDER BY pg_get_constraintdef(oid)) INTO actual FROM pg_constraint WHERE conrelid='habitflow_practice.habits'::regclass AND contype IN ('p','u','f','c') AND convalidated;
    IF actual IS DISTINCT FROM 'FOREIGN KEY (plan_id) REFERENCES monthly_plans(id)|PRIMARY KEY (id)' THEN RAISE EXCEPTION 'Incompatible constraints: habits: %',actual; END IF;
    SELECT string_agg(pg_get_constraintdef(oid), '|' ORDER BY pg_get_constraintdef(oid)) INTO actual FROM pg_constraint WHERE conrelid='habitflow_practice.schedules'::regclass AND contype IN ('p','u','f','c') AND convalidated;
    IF actual IS DISTINCT FROM 'CHECK ((recurrence = ''daily''::text))|CHECK ((start_date <= end_date))|FOREIGN KEY (habit_id) REFERENCES habits(id)|PRIMARY KEY (id)|UNIQUE (habit_id)' THEN RAISE EXCEPTION 'Incompatible constraints: schedules: %',actual; END IF;
    SELECT string_agg(pg_get_constraintdef(oid), '|' ORDER BY pg_get_constraintdef(oid)) INTO actual FROM pg_constraint WHERE conrelid='habitflow_practice.habit_definition_versions'::regclass AND contype IN ('p','u','f','c') AND convalidated;
    IF actual IS DISTINCT FROM 'CHECK (((effective_to IS NULL) OR (effective_to >= effective_from)))|CHECK ((name <> ''''::text))|FOREIGN KEY (habit_id) REFERENCES habits(id)|PRIMARY KEY (id)' THEN RAISE EXCEPTION 'Incompatible constraints: habit_definition_versions: %',actual; END IF;
    SELECT string_agg(pg_get_constraintdef(oid), '|' ORDER BY pg_get_constraintdef(oid)) INTO actual FROM pg_constraint WHERE conrelid='habitflow_practice.daily_completions'::regclass AND contype IN ('p','u','f','c') AND convalidated;
    IF actual IS DISTINCT FROM 'FOREIGN KEY (habit_id) REFERENCES habits(id)|PRIMARY KEY (habit_id, completion_date)' THEN RAISE EXCEPTION 'Incompatible constraints: daily_completions: %',actual; END IF;
END $$;

-- Deterministic fixtures use a dedicated prefix; existing rows are never updated.
INSERT INTO habitflow_practice.users VALUES ('86000000-0000-0000-0000-000000000001','hab86-practice-user','2026-01-01T00:00:00Z') ON CONFLICT DO NOTHING;
INSERT INTO habitflow_practice.monthly_plans VALUES ('hab86-plan','86000000-0000-0000-0000-000000000001',2026,1) ON CONFLICT DO NOTHING;
INSERT INTO habitflow_practice.habits VALUES
('hab86-read','hab86-plan','2026-01-01',NULL),('hab86-walk','hab86-plan','2026-01-01',NULL) ON CONFLICT DO NOTHING;
INSERT INTO habitflow_practice.schedules VALUES
('hab86-read-schedule','hab86-read','daily','2026-01-01','2026-01-31'),
('hab86-walk-schedule','hab86-walk','daily','2026-01-01','2026-01-31') ON CONFLICT DO NOTHING;
INSERT INTO habitflow_practice.habit_definition_versions VALUES
('hab86-read-v1','hab86-read','Read 10 pages','2026-01-01','2026-01-15'),
('hab86-read-v2','hab86-read','Read 20 pages','2026-01-16',NULL),
('hab86-walk-v1','hab86-walk','Walk','2026-01-01',NULL) ON CONFLICT DO NOTHING;
INSERT INTO habitflow_practice.daily_completions VALUES ('hab86-read','2026-01-20','2026-01-20T18:00:00Z')
ON CONFLICT (habit_id, completion_date) DO NOTHING;

-- Check fixture assumptions without changing pre-existing rows.
DO $$
BEGIN
    IF NOT EXISTS (SELECT FROM habitflow_practice.users WHERE id='86000000-0000-0000-0000-000000000001' AND auth_subject='hab86-practice-user')
    OR NOT EXISTS (SELECT FROM habitflow_practice.monthly_plans WHERE id='hab86-plan' AND user_id='86000000-0000-0000-0000-000000000001' AND year=2026 AND month=1)
    OR (SELECT count(*) FROM habitflow_practice.habits WHERE id IN ('hab86-read','hab86-walk') AND plan_id='hab86-plan' AND created_at=DATE '2026-01-01' AND archived_at IS NULL) <> 2
    OR (SELECT count(*) FROM habitflow_practice.schedules WHERE (id,habit_id) IN (('hab86-read-schedule','hab86-read'),('hab86-walk-schedule','hab86-walk')) AND recurrence='daily' AND start_date=DATE '2026-01-01' AND end_date=DATE '2026-01-31') <> 2
    OR (SELECT count(*) FROM habitflow_practice.habit_definition_versions WHERE (id,habit_id,name,effective_from,COALESCE(effective_to,DATE '2026-01-31')) IN (
        ('hab86-read-v1','hab86-read','Read 10 pages',DATE '2026-01-01',DATE '2026-01-15'),
        ('hab86-read-v2','hab86-read','Read 20 pages',DATE '2026-01-16',DATE '2026-01-31'),
        ('hab86-walk-v1','hab86-walk','Walk',DATE '2026-01-01',DATE '2026-01-31'))) <> 3
    OR EXISTS (SELECT FROM habitflow_practice.daily_completions WHERE habit_id='hab86-walk' AND completion_date=DATE '2026-01-20')
    THEN RAISE EXCEPTION 'Existing fixtures differ from exercise assumptions; inspect manually, no data overwritten'; END IF;
END $$;

-- Capture the existing timestamp: reruns preserve it even if it predates this exercise.
DO $$
DECLARE original TIMESTAMPTZ;
BEGIN
    SELECT completed_at INTO STRICT original FROM habitflow_practice.daily_completions
    WHERE habit_id='hab86-read' AND completion_date=DATE '2026-01-20';
    INSERT INTO habitflow_practice.daily_completions VALUES ('hab86-read','2026-01-20','2026-01-21T20:00:00Z')
    ON CONFLICT (habit_id, completion_date) DO NOTHING;
    IF (SELECT completed_at FROM habitflow_practice.daily_completions WHERE habit_id='hab86-read' AND completion_date=DATE '2026-01-20') IS DISTINCT FROM original
    THEN RAISE EXCEPTION 'Deduplication changed timestamp'; END IF;
    RAISE NOTICE 'PASS: duplicate preserves timestamp %',original;
END $$;

-- Expected errors roll back only their nested block. Unexpected errors abort.
DO $$
BEGIN
    IF EXISTS (SELECT FROM habitflow_practice.habits WHERE id='hab86-missing-parent') THEN
        RAISE EXCEPTION 'Reserved missing-parent identifier already exists';
    END IF;
    BEGIN
        INSERT INTO habitflow_practice.daily_completions VALUES ('hab86-missing-parent','2026-01-20',NOW());
        RAISE EXCEPTION 'Expected foreign key violation did not occur';
    EXCEPTION WHEN foreign_key_violation THEN RAISE NOTICE 'PASS: foreign key rejects missing habit';
    END;
    BEGIN
        INSERT INTO habitflow_practice.daily_completions VALUES ('hab86-read','2026-01-20',NOW());
        RAISE EXCEPTION 'Expected unique violation did not occur';
    EXCEPTION WHEN unique_violation THEN RAISE NOTICE 'PASS: composite primary key rejects duplicate';
    END;
END $$;

-- INNER JOIN: habits and their owning plan.
SELECT h.id, p.year, p.month FROM habitflow_practice.habits h
INNER JOIN habitflow_practice.monthly_plans p ON p.id=h.plan_id WHERE p.id='hab86-plan';

-- LEFT JOIN: put date filtering in ON so the uncompleted habit remains visible.
SELECT h.id, c.completion_date, c.completed_at FROM habitflow_practice.habits h
LEFT JOIN habitflow_practice.daily_completions c ON c.habit_id=h.id AND c.completion_date=DATE '2026-01-20'
WHERE h.plan_id='hab86-plan' ORDER BY h.id;

-- Six-table date-aware JOIN: ownership, schedule eligibility, historical name, completion.
SELECT u.id AS user_id,p.id AS plan_id,h.id AS habit_id,v.name,c.completion_date,c.completed_at
FROM habitflow_practice.users u
JOIN habitflow_practice.monthly_plans p ON p.user_id=u.id
JOIN habitflow_practice.habits h ON h.plan_id=p.id
JOIN habitflow_practice.schedules s ON s.habit_id=h.id
JOIN habitflow_practice.habit_definition_versions v ON v.habit_id=h.id
JOIN habitflow_practice.daily_completions c ON c.habit_id=h.id
WHERE u.id='86000000-0000-0000-0000-000000000001'
AND c.completion_date=DATE '2026-01-20'
AND c.completion_date BETWEEN s.start_date AND s.end_date
AND c.completion_date BETWEEN v.effective_from AND COALESCE(v.effective_to,s.end_date);

COMMIT;

