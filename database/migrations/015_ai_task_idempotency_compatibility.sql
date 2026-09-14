-- 兼容既有管理员任务重试：历史创建路径只有幂等摘要，没有请求指纹。
USE dongclaw;

ALTER TABLE ai_tasks
    DROP CHECK ck_ai_tasks_create_idempotency,
    ADD CONSTRAINT ck_ai_tasks_create_idempotency CHECK (
        request_fingerprint IS NULL OR idempotency_key_hash IS NOT NULL
    );
