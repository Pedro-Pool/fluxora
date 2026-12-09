ALTER TABLE public.tasks
    ADD COLUMN next_occurrence_generated BOOLEAN NOT NULL DEFAULT FALSE;