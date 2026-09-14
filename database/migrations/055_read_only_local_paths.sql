-- 支持任意本机路径的只读目录动作，并允许同一任务先读取再创建 U 盘成果。
USE dongclaw;

ALTER TABLE ai_local_action_batches
    DROP INDEX uk_ai_local_action_batches_task,
    ADD INDEX idx_ai_local_action_batches_task_created (task_id, id);

ALTER TABLE ai_local_actions
    DROP CHECK ck_ai_local_actions_type;

ALTER TABLE ai_local_actions
    ADD CONSTRAINT ck_ai_local_actions_type
        CHECK (action_type IN (
            'LIST_DIRECTORY', 'READ_TEXT', 'WRITE_TEXT', 'SEARCH_TEXT', 'RUN_PYTHON',
            'CREATE_ARTIFACT', 'IMPORT_MEDIA', 'PRODUCE_VIDEO'
        ));
