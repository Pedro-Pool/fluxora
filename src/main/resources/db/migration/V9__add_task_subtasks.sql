ALTER TABLE public.tasks
    ADD COLUMN parent_task_id BIGINT;

ALTER TABLE public.tasks
    ADD CONSTRAINT fk_tasks_parent_task
        FOREIGN KEY (parent_task_id)
            REFERENCES public.tasks(id)
            ON DELETE CASCADE;

ALTER TABLE public.tasks
    ADD CONSTRAINT chk_tasks_not_own_parent
        CHECK (
            parent_task_id IS NULL
                OR parent_task_id <> id
            );

CREATE INDEX idx_tasks_parent_task_id
    ON public.tasks(parent_task_id);
