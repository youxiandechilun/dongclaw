-- 增加手机渠道任务元数据与管理员撤销原因；不保存聊天正文和文件内容。
USE dongclaw;

ALTER TABLE chat_bindings
    ADD COLUMN revoked_reason VARCHAR(500) NULL
        COMMENT '管理员安全撤销原因' AFTER revoked_by_type;

CREATE TABLE chat_channel_tasks (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外手机任务编号',
    channel_id BIGINT UNSIGNED NOT NULL COMMENT '来源渠道',
    binding_id BIGINT UNSIGNED NOT NULL COMMENT '来源脱敏绑定',
    user_id BIGINT UNSIGNED NOT NULL COMMENT '所属用户',
    presence_session_id BIGINT UNSIGNED NOT NULL COMMENT '接收任务的在线客户端会话',
    platform_event_id_hash CHAR(64) NOT NULL COMMENT '平台事件编号摘要',
    source_type VARCHAR(16) NOT NULL COMMENT '文字、文件或混合消息',
    content_sha256 CHAR(64) NOT NULL COMMENT '正文与附件清单的接入侧摘要',
    assistant_public_id CHAR(26) NULL COMMENT '用户明确选择的助手编号',
    ai_task_id BIGINT UNSIGNED NULL COMMENT '确认接收后关联的 AI 任务',
    status VARCHAR(32) NOT NULL DEFAULT 'WAITING_CLIENT_CONFIRMATION' COMMENT '手机任务状态',
    estimated_points BIGINT UNSIGNED NULL COMMENT '确认前预计积分',
    settled_points BIGINT UNSIGNED NULL COMMENT '完成后实际结算积分',
    duration_ms BIGINT UNSIGNED NULL COMMENT '执行耗时',
    error_code VARCHAR(64) NULL COMMENT '失败类型',
    client_confirmed_at DATETIME(3) NULL COMMENT '客户端确认接收时间',
    started_at DATETIME(3) NULL COMMENT '执行开始时间',
    completed_at DATETIME(3) NULL COMMENT '终态时间',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_chat_channel_tasks_public_id (public_id),
    UNIQUE KEY uk_chat_channel_tasks_event (channel_id, platform_event_id_hash),
    KEY idx_chat_channel_tasks_user_created (user_id, created_at),
    KEY idx_chat_channel_tasks_status_created (status, created_at),
    CONSTRAINT fk_chat_channel_tasks_channel FOREIGN KEY (channel_id) REFERENCES chat_channels (id),
    CONSTRAINT fk_chat_channel_tasks_binding FOREIGN KEY (binding_id) REFERENCES chat_bindings (id),
    CONSTRAINT fk_chat_channel_tasks_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_chat_channel_tasks_presence
        FOREIGN KEY (presence_session_id) REFERENCES client_presence_sessions (id),
    CONSTRAINT fk_chat_channel_tasks_ai_task FOREIGN KEY (ai_task_id) REFERENCES ai_tasks (id),
    CONSTRAINT ck_chat_channel_tasks_source CHECK (source_type IN ('TEXT', 'FILE', 'MIXED')),
    CONSTRAINT ck_chat_channel_tasks_status CHECK (
        status IN (
            'WAITING_CLIENT_CONFIRMATION', 'ACCEPTED', 'RUNNING',
            'SUCCEEDED', 'FAILED', 'CANCELLED'
        )
    )
) ENGINE=InnoDB COMMENT='手机聊天任务必要元数据，不保存正文和文件';
