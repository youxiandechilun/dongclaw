-- 为客户端发送消息增加会话内幂等约束，防止网络重试重复创建任务。
USE dongclaw;

ALTER TABLE chat_messages
    ADD COLUMN idempotency_key_hash CHAR(64) NULL COMMENT '会话内发送幂等键摘要'
        AFTER task_id,
    ADD COLUMN request_fingerprint CHAR(64) NULL COMMENT '消息请求指纹'
        AFTER idempotency_key_hash,
    ADD UNIQUE KEY uk_chat_messages_session_idempotency (session_id, idempotency_key_hash),
    ADD CONSTRAINT ck_chat_messages_idempotency CHECK (
        (idempotency_key_hash IS NULL AND request_fingerprint IS NULL)
        OR (idempotency_key_hash IS NOT NULL AND request_fingerprint IS NOT NULL)
    );
