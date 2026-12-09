CREATE TABLE public.recurrence_series (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL,
    created_by_id BIGINT NOT NULL,
    frequency VARCHAR(10) NOT NULL,
    interval_value INTEGER NOT NULL,
    start_date DATE NOT NULL,
    start_time TIME,
    timezone VARCHAR(64) NOT NULL,
    end_type VARCHAR(25) NOT NULL,
    end_date DATE,
    max_occurrences INTEGER,
    occurrences_created INTEGER NOT NULL DEFAULT 1,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_recurrence_series_project
                      FOREIGN KEY (project_id)
                      REFERENCES public.projects(id)
                      ON DELETE CASCADE,

    CONSTRAINT fk_recurrence_series_created_by
                      FOREIGN KEY (created_by_id)
                      REFERENCES public.users(id)
                      ON DELETE RESTRICT,

    CONSTRAINT chk_recurrence_series_frequency
                      CHECK (frequency IN ('DAILY', 'WEEKLY', 'MONTHLY')),

    CONSTRAINT chk_recurrence_series_interval
                      CHECK (interval_value > 0),

    CONSTRAINT chk_recurrence_series_end_type
        CHECK (end_type IN ('NEVER', 'AFTER_OCCURRENCES', 'ON_DATE')),

    CONSTRAINT chk_recurrence_series_end_config
                      CHECK (
                          (end_type = 'NEVER'
                              AND end_date IS NULL
                              AND max_occurrences IS NULL)
                          OR
                          (end_type = 'AFTER_OCCURRENCES'
                              AND max_occurrences > 0
                              AND end_date IS NULL)
                          OR
                          (end_type = 'ON_DATE'
                              AND end_date IS NOT NULL
                              AND max_occurrences IS NULL)
                      ),

    CONSTRAINT chk_recurrence_series_occurrences
                      CHECK (occurrences_created > 0),


    CONSTRAINT chk_recurrence_series_status
                      CHECK (status IN ('ACTIVE', 'CANCELED', 'ENDED'))
);

CREATE INDEX idx_recurrence_series_project_id
        ON public.recurrence_series(project_id);

CREATE INDEX idx_recurrence_series_create_by_id
        ON public.recurrence_series(created_by_id);

CREATE TABLE public.recurrence_series_week_days (
    id BIGSERIAL PRIMARY KEY,
    recurrence_series_id BIGINT NOT NULL,
    week_day VARCHAR(10) NOT NULL,

    CONSTRAINT fk_recurrence_week_days_series
                    FOREIGN KEY (recurrence_series_id)
                    REFERENCES public.recurrence_series(id)
                    ON DELETE CASCADE,

    CONSTRAINT chk_recurrence_week_days
                    CHECK (
                        week_day IN (
                            'MONDAY',
                            'TUESDAY',
                            'WEDNESDAY',
                            'THURSDAY',
                            'FRIDAY',
                            'SATURDAY',
                            'SUNDAY'
                            )
                        ),

    CONSTRAINT uk_recurrence_series_week_day
                    UNIQUE (recurrence_series_id, week_day)
);

ALTER TABLE public.tasks
        ADD COLUMN recurrence_series_id BIGINT,
        ADD COLUMN recurrence_sequence INTEGER;

ALTER TABLE public.tasks
        ADD CONSTRAINT fk_tasks_recurrence_series
        FOREIGN KEY (recurrence_series_id)
        REFERENCES public.recurrence_series(id)
        ON DELETE RESTRICT;

ALTER TABLE public.tasks
        ADD CONSTRAINT chk_tasks_recurrence_sequence
        CHECK (
            (recurrence_series_id IS NULL AND recurrence_sequence IS NULL)
            OR
            (recurrence_series_id IS NOT NULL AND recurrence_sequence > 0)
            );

ALTER TABLE public.tasks
        ADD COLUMN due_time TIME;

CREATE UNIQUE INDEX uk_tasks_recurrence_sequence
        ON public.tasks(recurrence_series_id, recurrence_sequence);

CREATE INDEX idx_tasks_recurrence_series_id
        ON public.tasks(recurrence_series_id);