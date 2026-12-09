CREATE TABLE public.rollback_probe (id INTEGER PRIMARY KEY);
INSERT INTO public.rollback_probe VALUES (1);
DO $$
BEGIN
    RAISE EXCEPTION 'HAB-88 intentional transactional failure';
END $$;
