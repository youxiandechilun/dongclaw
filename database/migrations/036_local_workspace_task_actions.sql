-- 为客户端 AI 任务增加本地工作区动作队列；云端不保存本地绝对路径。
USE dongclaw;

ALTER TABLE ai_tasks
    ADD COLUMN local_workspace_enabled BOOLEAN NOT NULL DEFAULT FALSE
        COMMENT '创建任务时客户端是否绑定本地工作区' AFTER input_type;

CREATE TABLE ai_local_action_batches (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    public_id CHAR(26) NOT NULL,
    task_id BIGINT UNSIGNED NOT NULL,
    local_stage_id BIGINT UNSIGNED NOT NULL,
    assistant_draft MEDIUMTEXT NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    first_input_units BIGINT UNSIGNED NULL,
    first_output_units BIGINT UNSIGNED NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    completed_at DATETIME(3) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_ai_local_action_batches_public_id (public_id),
    UNIQUE KEY uk_ai_local_action_batches_task (task_id),
    CONSTRAINT fk_ai_local_action_batches_task
        FOREIGN KEY (task_id) REFERENCES ai_tasks (id) ON DELETE CASCADE,
    CONSTRAINT fk_ai_local_action_batches_stage
        FOREIGN KEY (local_stage_id) REFERENCES ai_task_stages (id) ON DELETE CASCADE,
    CONSTRAINT ck_ai_local_action_batches_status
        CHECK (status IN ('PENDING', 'RESULTS_RECEIVED', 'SUCCEEDED', 'FAILED', 'CANCELLED'))
) ENGINE=InnoDB;

CREATE TABLE ai_local_actions (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    public_id CHAR(26) NOT NULL,
    batch_id BIGINT UNSIGNED NOT NULL,
    sequence_number INT UNSIGNED NOT NULL,
    action_type VARCHAR(32) NOT NULL,
    relative_path VARCHAR(1024) NULL,
    search_pattern VARCHAR(500) NULL,
    content MEDIUMTEXT NULL,
    arguments_json JSON NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    exit_code INT NULL,
    stdout MEDIUMTEXT NULL,
    stderr MEDIUMTEXT NULL,
    error_message VARCHAR(500) NULL,
    completed_at DATETIME(3) NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_ai_local_actions_public_id (public_id),
    UNIQUE KEY uk_ai_local_actions_sequence (batch_id, sequence_number),
    CONSTRAINT fk_ai_local_actions_batch
        FOREIGN KEY (batch_id) REFERENCES ai_local_action_batches (id) ON DELETE CASCADE,
    CONSTRAINT ck_ai_local_actions_type
        CHECK (action_type IN ('READ_TEXT', 'WRITE_TEXT', 'SEARCH_TEXT', 'RUN_PYTHON')),
    CONSTRAINT ck_ai_local_actions_status
        CHECK (status IN ('PENDING', 'SUCCEEDED', 'FAILED'))
) ENGINE=InnoDB;
