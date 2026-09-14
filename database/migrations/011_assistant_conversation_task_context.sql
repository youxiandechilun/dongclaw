-- 建立官方 dong虾配置、客户端会话消息，并让 AI 任务保存来源上下文。
USE dongclaw;

CREATE TABLE official_assistants (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外助手编号',
    assistant_code VARCHAR(32) NOT NULL COMMENT '稳定助手代码',
    created_by BIGINT UNSIGNED NOT NULL COMMENT '创建管理员内部主键',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_official_assistants_public_id (public_id),
    UNIQUE KEY uk_official_assistants_code (assistant_code),
    CONSTRAINT fk_official_assistants_creator
        FOREIGN KEY (created_by) REFERENCES administrators (id)
) ENGINE=InnoDB COMMENT='官方 dong虾 逻辑身份';

CREATE TABLE official_assistant_versions (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外配置版本编号',
    assistant_id BIGINT UNSIGNED NOT NULL COMMENT '官方助手内部主键',
    configuration_version BIGINT UNSIGNED NOT NULL COMMENT '配置版本',
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT' COMMENT '配置状态',
    name VARCHAR(64) NOT NULL COMMENT '助手名称',
    role_summary VARCHAR(255) NOT NULL COMMENT '岗位定位摘要',
    role_instruction TEXT NOT NULL COMMENT '角色指令',
    greeting VARCHAR(500) NOT NULL COMMENT '新会话开场语',
    scene_code VARCHAR(64) NOT NULL COMMENT '任务场景代码',
    billing_rule_key VARCHAR(64) NOT NULL COMMENT '积分规则稳定业务键',
    avatar_url VARCHAR(1024) NOT NULL COMMENT '头像资源地址',
    avatar_resource_version BIGINT UNSIGNED NOT NULL COMMENT '头像资源版本',
    sort_order INT UNSIGNED NOT NULL COMMENT '客户端排序',
    published_at DATETIME(3) NULL COMMENT '发布时间',
    disabled_at DATETIME(3) NULL COMMENT '停用时间',
    created_by BIGINT UNSIGNED NOT NULL COMMENT '创建管理员内部主键',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    active_assistant_id BIGINT UNSIGNED GENERATED ALWAYS AS (
        CASE WHEN status = 'ACTIVE' THEN assistant_id ELSE NULL END
    ) STORED COMMENT '生效配置唯一键',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_official_assistant_versions_public_id (public_id),
    UNIQUE KEY uk_official_assistant_versions_number (assistant_id, configuration_version),
    UNIQUE KEY uk_official_assistant_versions_active (active_assistant_id),
    KEY idx_official_assistant_versions_status_order (status, sort_order),
    CONSTRAINT fk_official_assistant_versions_assistant
        FOREIGN KEY (assistant_id) REFERENCES official_assistants (id),
    CONSTRAINT fk_official_assistant_versions_creator
        FOREIGN KEY (created_by) REFERENCES administrators (id)
) ENGINE=InnoDB COMMENT='版本化官方 dong虾 配置';

CREATE TABLE chat_sessions (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外会话编号',
    user_id BIGINT UNSIGNED NOT NULL COMMENT '所属用户内部主键',
    assistant_type VARCHAR(32) NOT NULL COMMENT '助手类型',
    official_assistant_id BIGINT UNSIGNED NULL COMMENT '官方助手内部主键',
    title VARCHAR(128) NOT NULL COMMENT '会话标题',
    pinned BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否置顶',
    last_active_at DATETIME(3) NOT NULL COMMENT '最近活跃时间',
    deleted_at DATETIME(3) NULL COMMENT '用户删除时间',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_chat_sessions_public_id (public_id),
    KEY idx_chat_sessions_user_active (user_id, deleted_at, last_active_at),
    KEY idx_chat_sessions_assistant (official_assistant_id, deleted_at, last_active_at),
    CONSTRAINT fk_chat_sessions_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_chat_sessions_official_assistant
        FOREIGN KEY (official_assistant_id) REFERENCES official_assistants (id),
    CONSTRAINT ck_chat_sessions_assistant CHECK (
        assistant_type = 'OFFICIAL' AND official_assistant_id IS NOT NULL
    )
) ENGINE=InnoDB COMMENT='客户端助手会话';

CREATE TABLE chat_messages (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外消息编号',
    session_id BIGINT UNSIGNED NOT NULL COMMENT '会话内部主键',
    role VARCHAR(32) NOT NULL COMMENT '消息角色',
    origin VARCHAR(32) NOT NULL COMMENT '消息来源',
    origin_channel_label VARCHAR(64) NULL COMMENT '手机渠道来源显示名',
    content MEDIUMTEXT NOT NULL COMMENT '消息正文',
    task_id BIGINT UNSIGNED NULL COMMENT '触发或生成消息的任务内部主键',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_chat_messages_public_id (public_id),
    KEY idx_chat_messages_session_created (session_id, created_at, id),
    KEY idx_chat_messages_task (task_id),
    CONSTRAINT fk_chat_messages_session FOREIGN KEY (session_id) REFERENCES chat_sessions (id),
    CONSTRAINT ck_chat_messages_role CHECK (role IN ('USER', 'ASSISTANT')),
    CONSTRAINT ck_chat_messages_origin CHECK (origin IN ('CLIENT', 'CHAT_CHANNEL'))
) ENGINE=InnoDB COMMENT='客户端会话消息';

ALTER TABLE ai_tasks
    ADD COLUMN session_id BIGINT UNSIGNED NULL COMMENT '来源会话内部主键' AFTER device_id,
    ADD COLUMN source_message_id BIGINT UNSIGNED NULL COMMENT '触发消息内部主键' AFTER session_id,
    ADD KEY idx_ai_tasks_session_created (session_id, created_at),
    ADD CONSTRAINT fk_ai_tasks_session FOREIGN KEY (session_id) REFERENCES chat_sessions (id),
    ADD CONSTRAINT fk_ai_tasks_source_message
        FOREIGN KEY (source_message_id) REFERENCES chat_messages (id);

ALTER TABLE chat_messages
    ADD CONSTRAINT fk_chat_messages_task FOREIGN KEY (task_id) REFERENCES ai_tasks (id);
