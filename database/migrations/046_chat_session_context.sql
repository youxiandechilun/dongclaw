-- 为客户端会话保存压缩摘要与压缩边界，支持 200K 上下文容量和手动压缩。
USE dongclaw;

CREATE TABLE chat_session_contexts (
    session_id BIGINT UNSIGNED NOT NULL COMMENT '会话内部主键',
    summary MEDIUMTEXT NOT NULL COMMENT '已压缩的历史摘要',
    through_message_id BIGINT UNSIGNED NOT NULL COMMENT '摘要覆盖到的消息内部主键',
    estimated_units BIGINT UNSIGNED NOT NULL COMMENT '摘要估算上下文单位',
    compacted_at DATETIME(3) NOT NULL COMMENT '最近压缩时间',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (session_id),
    KEY idx_chat_session_contexts_message (through_message_id),
    CONSTRAINT fk_chat_session_contexts_session
        FOREIGN KEY (session_id) REFERENCES chat_sessions (id),
    CONSTRAINT fk_chat_session_contexts_message
        FOREIGN KEY (through_message_id) REFERENCES chat_messages (id)
) ENGINE=InnoDB COMMENT='客户端会话上下文压缩快照';
