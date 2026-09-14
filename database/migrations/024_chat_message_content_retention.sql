-- 将完整会话正文改为有限期中转，并支持客户端落盘确认后清除。
USE dongclaw;

ALTER TABLE chat_messages
    ADD COLUMN content_sha256 CHAR(64) NULL
        COMMENT '消息正文 SHA-256 摘要' AFTER content,
    ADD COLUMN content_expires_at DATETIME(3) NULL
        COMMENT '云端正文最晚清除时间' AFTER content_sha256,
    ADD COLUMN content_acknowledged_at DATETIME(3) NULL
        COMMENT '客户端确认已写入 U 盘时间' AFTER content_expires_at,
    ADD COLUMN content_cleared_at DATETIME(3) NULL
        COMMENT '云端正文清除时间' AFTER content_acknowledged_at;

UPDATE chat_messages
SET content_sha256 = SHA2(content, 256),
    content_expires_at = DATE_ADD(created_at, INTERVAL 24 HOUR)
WHERE content_sha256 IS NULL;

ALTER TABLE chat_messages
    MODIFY COLUMN content MEDIUMTEXT NULL COMMENT '有限期中转的消息正文',
    MODIFY COLUMN content_sha256 CHAR(64) NOT NULL COMMENT '消息正文 SHA-256 摘要',
    MODIFY COLUMN content_expires_at DATETIME(3) NOT NULL COMMENT '云端正文最晚清除时间',
    ADD KEY idx_chat_messages_content_expiry (content_expires_at, content_cleared_at),
    ADD CONSTRAINT ck_chat_messages_content_retention CHECK (
        (content IS NOT NULL AND content_cleared_at IS NULL)
        OR (content IS NULL AND content_cleared_at IS NOT NULL)
    );
