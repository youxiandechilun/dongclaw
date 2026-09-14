-- 为管理员 AI 任务积分返还增加可并发声明的幂等状态。
USE dongclaw;

ALTER TABLE ai_task_point_refunds
    MODIFY COLUMN point_transaction_id BIGINT UNSIGNED NULL
        COMMENT '完成后关联的积分流水内部主键',
    ADD COLUMN status VARCHAR(32) NOT NULL DEFAULT 'PROCESSING'
        COMMENT '返还处理状态' AFTER idempotency_key_hash,
    ADD COLUMN request_fingerprint CHAR(64) NOT NULL
        COMMENT '幂等请求指纹' AFTER status,
    ADD CONSTRAINT ck_ai_task_point_refunds_status CHECK (
        (status = 'PROCESSING' AND point_transaction_id IS NULL)
        OR (status = 'COMPLETED' AND point_transaction_id IS NOT NULL)
    );
