-- 建立自定义 dong虾、版本化角色指令、创建向导和创建幂等记录。
USE dongclaw;

CREATE TABLE custom_assistant_creation_settings (
    singleton_key TINYINT UNSIGNED NOT NULL COMMENT '固定为一',
    scene_route_id BIGINT UNSIGNED NOT NULL COMMENT '创建向导文本模型场景路由',
    billing_rule_id BIGINT UNSIGNED NOT NULL COMMENT '创建向导积分规则',
    maximum_turns INT UNSIGNED NOT NULL COMMENT '单次向导最大用户轮次',
    maximum_output_units INT UNSIGNED NOT NULL COMMENT '单次 AI 输出单位上限',
    request_timeout_seconds INT UNSIGNED NOT NULL COMMENT '单次 AI 调用超时',
    estimated_points BIGINT UNSIGNED NOT NULL COMMENT '创建向导预计积分',
    avatar_free_regenerations INT UNSIGNED NOT NULL COMMENT '头像免费重新生成次数',
    updated_by BIGINT UNSIGNED NOT NULL COMMENT '最后修改管理员内部主键',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (singleton_key),
    CONSTRAINT fk_custom_creation_settings_route
        FOREIGN KEY (scene_route_id) REFERENCES ai_scene_routes (id),
    CONSTRAINT fk_custom_creation_settings_billing
        FOREIGN KEY (billing_rule_id) REFERENCES point_billing_rules (id),
    CONSTRAINT fk_custom_creation_settings_updater
        FOREIGN KEY (updated_by) REFERENCES administrators (id),
    CONSTRAINT ck_custom_creation_settings_singleton CHECK (singleton_key = 1),
    CONSTRAINT ck_custom_creation_settings_turns CHECK (maximum_turns BETWEEN 4 AND 30),
    CONSTRAINT ck_custom_creation_settings_output CHECK (
        maximum_output_units BETWEEN 128 AND 32768
    ),
    CONSTRAINT ck_custom_creation_settings_timeout CHECK (
        request_timeout_seconds BETWEEN 5 AND 300
    ),
    CONSTRAINT ck_custom_creation_settings_regenerations CHECK (
        avatar_free_regenerations <= 20
    )
) ENGINE=InnoDB COMMENT='自定义 dong虾 AI 创建向导配置';

CREATE TABLE assistant_wizard_sessions (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外向导会话编号',
    user_id BIGINT UNSIGNED NOT NULL COMMENT '所属用户内部主键',
    step VARCHAR(32) NOT NULL DEFAULT 'SCENARIO' COMMENT '当前向导步骤',
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE' COMMENT '向导状态',
    draft_name VARCHAR(64) NULL COMMENT '已生成或确认的名称草稿',
    draft_role_instruction MEDIUMTEXT NULL COMMENT '已生成的角色指令草稿',
    role_positioning VARCHAR(255) NULL COMMENT '岗位定位草稿',
    tone_and_style VARCHAR(255) NULL COMMENT '表达风格草稿',
    default_delivery_format VARCHAR(64) NULL COMMENT '默认交付格式草稿',
    workflow_preference VARCHAR(500) NULL COMMENT '工作流程偏好草稿',
    estimated_points BIGINT UNSIGNED NOT NULL COMMENT '创建时预计积分快照',
    settings_version BIGINT UNSIGNED NOT NULL COMMENT '创建向导配置版本快照',
    user_turn_count INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '用户回复轮次',
    completed_at DATETIME(3) NULL COMMENT '向导完成时间',
    expires_at DATETIME(3) NOT NULL COMMENT '会话过期时间',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_assistant_wizard_sessions_public_id (public_id),
    KEY idx_assistant_wizard_sessions_user_status (user_id, status, updated_at),
    CONSTRAINT fk_assistant_wizard_sessions_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT ck_assistant_wizard_sessions_step CHECK (
        step IN ('SCENARIO', 'ROLE', 'NAME', 'AVATAR', 'SUMMARY', 'COMPLETED')
    ),
    CONSTRAINT ck_assistant_wizard_sessions_status CHECK (
        status IN ('ACTIVE', 'COMPLETED', 'EXPIRED', 'CANCELLED')
    )
) ENGINE=InnoDB COMMENT='自定义 dong虾 AI 创建向导会话';

CREATE TABLE assistant_wizard_turns (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外轮次编号',
    wizard_session_id BIGINT UNSIGNED NOT NULL COMMENT '所属向导会话',
    role VARCHAR(32) NOT NULL COMMENT '向导或用户',
    content MEDIUMTEXT NOT NULL COMMENT '轮次正文',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_assistant_wizard_turns_public_id (public_id),
    KEY idx_assistant_wizard_turns_session_created
        (wizard_session_id, created_at, id),
    CONSTRAINT fk_assistant_wizard_turns_session
        FOREIGN KEY (wizard_session_id) REFERENCES assistant_wizard_sessions (id),
    CONSTRAINT ck_assistant_wizard_turns_role CHECK (role IN ('WIZARD', 'USER'))
) ENGINE=InnoDB COMMENT='自定义 dong虾创建向导对话轮次';

CREATE TABLE assistant_wizard_suggested_replies (
    turn_id BIGINT UNSIGNED NOT NULL COMMENT '向导轮次内部主键',
    sort_order INT UNSIGNED NOT NULL COMMENT '展示顺序',
    reply_text VARCHAR(255) NOT NULL COMMENT '可点选示例回答',
    PRIMARY KEY (turn_id, sort_order),
    CONSTRAINT fk_assistant_wizard_replies_turn
        FOREIGN KEY (turn_id) REFERENCES assistant_wizard_turns (id)
        ON DELETE CASCADE
) ENGINE=InnoDB COMMENT='创建向导轮次建议回答';

CREATE TABLE assistant_wizard_confirmed_fields (
    wizard_session_id BIGINT UNSIGNED NOT NULL COMMENT '所属向导会话',
    field_key VARCHAR(64) NOT NULL COMMENT '确认字段稳定键',
    label VARCHAR(64) NOT NULL COMMENT '字段显示名',
    field_value VARCHAR(1000) NOT NULL COMMENT '已确认内容',
    sort_order INT UNSIGNED NOT NULL COMMENT '展示顺序',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (wizard_session_id, field_key),
    KEY idx_assistant_wizard_fields_order (wizard_session_id, sort_order),
    CONSTRAINT fk_assistant_wizard_fields_session
        FOREIGN KEY (wizard_session_id) REFERENCES assistant_wizard_sessions (id)
        ON DELETE CASCADE
) ENGINE=InnoDB COMMENT='创建向导已确认字段';

CREATE TABLE custom_assistants (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外助手编号',
    user_id BIGINT UNSIGNED NOT NULL COMMENT '所属用户内部主键',
    wizard_session_id BIGINT UNSIGNED NOT NULL COMMENT '来源创建向导会话',
    name VARCHAR(64) NOT NULL COMMENT '助手名称',
    normalized_name VARCHAR(64) NOT NULL COMMENT '用于唯一校验的规范化名称',
    avatar_resource_id BIGINT UNSIGNED NOT NULL COMMENT '当前头像资源内部主键',
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE' COMMENT '助手状态',
    installed_skill_count INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '已安装 Skill 数量',
    deleted_at DATETIME(3) NULL COMMENT '用户删除时间',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    active_name VARCHAR(64) GENERATED ALWAYS AS (
        CASE WHEN status = 'ACTIVE' THEN normalized_name ELSE NULL END
    ) STORED COMMENT '用户内生效名称唯一键',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_custom_assistants_public_id (public_id),
    UNIQUE KEY uk_custom_assistants_wizard (wizard_session_id),
    UNIQUE KEY uk_custom_assistants_user_active_name (user_id, active_name),
    KEY idx_custom_assistants_user_status_updated (user_id, status, updated_at),
    CONSTRAINT fk_custom_assistants_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_custom_assistants_wizard
        FOREIGN KEY (wizard_session_id) REFERENCES assistant_wizard_sessions (id),
    CONSTRAINT fk_custom_assistants_avatar
        FOREIGN KEY (avatar_resource_id) REFERENCES avatar_resources (id),
    CONSTRAINT ck_custom_assistants_status CHECK (status IN ('ACTIVE', 'DELETED'))
) ENGINE=InnoDB COMMENT='用户自定义 dong虾逻辑身份';

CREATE TABLE custom_assistant_role_versions (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外角色版本编号',
    assistant_id BIGINT UNSIGNED NOT NULL COMMENT '自定义助手内部主键',
    configuration_version BIGINT UNSIGNED NOT NULL COMMENT '角色配置版本',
    status VARCHAR(32) NOT NULL COMMENT '角色版本状态',
    role_positioning VARCHAR(255) NOT NULL COMMENT '岗位定位',
    tone_and_style VARCHAR(255) NOT NULL COMMENT '表达风格',
    default_delivery_format VARCHAR(64) NOT NULL COMMENT '默认交付格式',
    workflow_preference VARCHAR(500) NOT NULL COMMENT '工作流程偏好',
    role_instruction MEDIUMTEXT NOT NULL COMMENT '完整角色指令',
    last_updated_by VARCHAR(32) NOT NULL COMMENT '用户编辑或 AI 向导',
    active_assistant_id BIGINT UNSIGNED GENERATED ALWAYS AS (
        CASE WHEN status = 'ACTIVE' THEN assistant_id ELSE NULL END
    ) STORED COMMENT '生效角色版本唯一键',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_custom_role_versions_public_id (public_id),
    UNIQUE KEY uk_custom_role_versions_number (assistant_id, configuration_version),
    UNIQUE KEY uk_custom_role_versions_active (active_assistant_id),
    CONSTRAINT fk_custom_role_versions_assistant
        FOREIGN KEY (assistant_id) REFERENCES custom_assistants (id),
    CONSTRAINT ck_custom_role_versions_status CHECK (
        status IN ('ACTIVE', 'HISTORICAL')
    ),
    CONSTRAINT ck_custom_role_versions_updater CHECK (
        last_updated_by IN ('USER_EDIT', 'AI_WIZARD')
    )
) ENGINE=InnoDB COMMENT='版本化自定义 dong虾角色指令';

CREATE TABLE custom_assistant_role_items (
    role_version_id BIGINT UNSIGNED NOT NULL COMMENT '所属角色版本',
    item_type VARCHAR(32) NOT NULL COMMENT '能力、排除任务或需询问事项',
    sort_order INT UNSIGNED NOT NULL COMMENT '展示顺序',
    item_text VARCHAR(500) NOT NULL COMMENT '条目内容',
    PRIMARY KEY (role_version_id, item_type, sort_order),
    CONSTRAINT fk_custom_role_items_version
        FOREIGN KEY (role_version_id) REFERENCES custom_assistant_role_versions (id)
        ON DELETE CASCADE,
    CONSTRAINT ck_custom_role_items_type CHECK (
        item_type IN ('CAPABLE_TASK', 'EXCLUDED_TASK', 'QUESTION')
    )
) ENGINE=InnoDB COMMENT='自定义 dong虾角色结构化条目';

CREATE TABLE custom_assistant_role_examples (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外示例编号',
    role_version_id BIGINT UNSIGNED NOT NULL COMMENT '所属角色版本',
    user_message VARCHAR(2000) NOT NULL COMMENT '用户示例消息',
    assistant_reply VARCHAR(5000) NOT NULL COMMENT '助手示例回复',
    sort_order INT UNSIGNED NOT NULL COMMENT '展示顺序',
    PRIMARY KEY (id),
    UNIQUE KEY uk_custom_role_examples_public_id (public_id),
    KEY idx_custom_role_examples_version_order (role_version_id, sort_order, id),
    CONSTRAINT fk_custom_role_examples_version
        FOREIGN KEY (role_version_id) REFERENCES custom_assistant_role_versions (id)
        ON DELETE CASCADE
) ENGINE=InnoDB COMMENT='自定义 dong虾角色对话示例';

CREATE TABLE custom_assistant_creation_requests (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    user_id BIGINT UNSIGNED NOT NULL COMMENT '请求用户内部主键',
    idempotency_key_hash CHAR(64) NOT NULL COMMENT '幂等键摘要',
    request_fingerprint CHAR(64) NOT NULL COMMENT '请求参数指纹',
    assistant_id BIGINT UNSIGNED NOT NULL COMMENT '创建结果助手内部主键',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_custom_creation_requests_user_key (user_id, idempotency_key_hash),
    CONSTRAINT fk_custom_creation_requests_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_custom_creation_requests_assistant
        FOREIGN KEY (assistant_id) REFERENCES custom_assistants (id)
) ENGINE=InnoDB COMMENT='自定义 dong虾创建幂等结果';

ALTER TABLE chat_sessions
    DROP CHECK ck_chat_sessions_assistant,
    ADD COLUMN custom_assistant_id BIGINT UNSIGNED NULL
        COMMENT '自定义助手内部主键' AFTER official_assistant_id,
    ADD KEY idx_chat_sessions_custom_assistant
        (custom_assistant_id, deleted_at, last_active_at),
    ADD CONSTRAINT fk_chat_sessions_custom_assistant
        FOREIGN KEY (custom_assistant_id) REFERENCES custom_assistants (id),
    ADD CONSTRAINT ck_chat_sessions_assistant CHECK (
        (assistant_type = 'OFFICIAL'
            AND official_assistant_id IS NOT NULL
            AND custom_assistant_id IS NULL)
        OR (assistant_type = 'CUSTOM'
            AND official_assistant_id IS NULL
            AND custom_assistant_id IS NOT NULL)
    );
