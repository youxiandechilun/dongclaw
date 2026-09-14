-- 补齐客户端 AI 任务的来源、助手版本及创建/确认幂等上下文。
USE dongclaw;

ALTER TABLE ai_tasks
    MODIFY COLUMN device_id BIGINT UNSIGNED NULL COMMENT '可选的来源设备内部主键',
    ADD COLUMN assistant_version_id BIGINT UNSIGNED NULL
        COMMENT '官方助手配置版本快照' AFTER source_message_id,
    ADD COLUMN request_fingerprint CHAR(64) NULL
        COMMENT '创建任务请求指纹' AFTER idempotency_key_hash,
    ADD COLUMN confirmation_idempotency_key_hash CHAR(64) NULL
        COMMENT '用户确认幂等键摘要' AFTER request_fingerprint,
    ADD COLUMN confirmation_request_fingerprint CHAR(64) NULL
        COMMENT '用户确认请求指纹' AFTER confirmation_idempotency_key_hash,
    ADD KEY idx_ai_tasks_source_message (source_message_id),
    ADD CONSTRAINT fk_ai_tasks_assistant_version
        FOREIGN KEY (assistant_version_id) REFERENCES official_assistant_versions (id),
    ADD CONSTRAINT ck_ai_tasks_create_idempotency CHECK (
        (idempotency_key_hash IS NULL AND request_fingerprint IS NULL)
        OR (idempotency_key_hash IS NOT NULL AND request_fingerprint IS NOT NULL)
    ),
    ADD CONSTRAINT ck_ai_tasks_confirmation_idempotency CHECK (
        (confirmation_idempotency_key_hash IS NULL
            AND confirmation_request_fingerprint IS NULL)
        OR (confirmation_idempotency_key_hash IS NOT NULL
            AND confirmation_request_fingerprint IS NOT NULL)
    );
