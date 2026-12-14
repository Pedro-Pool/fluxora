ALTER TABLE public.task_reminders
DROP CONSTRAINT uk_task_reminders_task_type;

CREATE UNIQUE INDEX uk_task_reminders_active_type
    ON public.task_reminders(task_id, reminder_type)
    WHERE status <> 'CANCELED';

CREATE TABLE public.recurrence_series_reminder_types (
    recurrence_series_id BIGINT NOT NULL,
    reminder_type VARCHAR(30) NOT NULL,

    CONSTRAINT pk_recurrence_series_reminder_types
     PRIMARY KEY (recurrence_series_id, reminder_type),

    CONSTRAINT fk_recurrence_series_reminder_types_series
     FOREIGN KEY (recurrence_series_id)
         REFERENCES public.recurrence_series(id),

    CONSTRAINT chk_recurrence_series_reminder_types_type
     CHECK (reminder_type IN (
                              'AT_DUE_TIME',
                              '15_MINUTES',
                              '30_MINUTES',
                              '1_HOUR',
                              '2_HOURS',
                              '1_DAY',
                              '2_DAYS',
                              '1_WEEK'
         ))
);