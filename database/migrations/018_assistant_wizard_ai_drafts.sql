-- 补充自定义 dong虾向导的配置快照、并发状态、结构化角色草稿和 AI 调用记录。
USE dongclaw;

ALTER TABLE assistant_wizard_sessions
    ADD COLUMN scene_route_id BIGINT UNSIGNED NULL
        COMMENT '创建时场景路由快照' AFTER settings_version,
    ADD COLUMN billing_rule_id BIGINT UNSIGNED NULL
        COMMENT '创建时积分规则快照' AFTER scene_route_id,
    ADD COLUMN maximum_turns INT UNSIGNED NULL
        COMMENT '创建时最大用户轮次快照' AFTER billing_rule_id,
    ADD COLUMN maximum_output_units INT UNSIGNED NULL
        COMMENT '创建时单次输出上限快照' AFTER maximum_turns,
    ADD COLUMN request_timeout_seconds INT UNSIGNED NULL
        COMMENT '创建时单次调用超时快照' AFTER maximum_output_units,
    ADD CONSTRAINT fk_assistant_wizard_sessions_route
        FOREIGN KEY (scene_route_id) REFERENCES ai_scene_routes (id),
    ADD CONSTRAINT fk_assistant_wizard_sessions_billing
        FOREIGN KEY (billing_rule_id) REFERENCES point_billing_rules (id),
    ADD CONSTRAINT ck_assistant_wizard_sessions_turn_snapshot CHECK (
        maximum_turns IS NULL OR maximum_turns BETWEEN 4 AND 30
    ),
    ADD CONSTRAINT ck_assistant_wizard_sessions_output_snapshot CHECK (
        maximum_output_units IS NULL
        OR maximum_output_units BETWEEN 128 AND 32768
    ),
    ADD CONSTRAINT ck_assistant_wizard_sessions_timeout_snapshot CHECK (
        request_timeout_seconds IS NULL
        OR request_timeout_seconds BETWEEN 5 AND 300
    ),
    DROP CHECK ck_assistant_wizard_sessions_status,
    ADD CONSTRAINT ck_assistant_wizard_sessions_status CHECK (
        status IN ('ACTIVE', 'PROCESSING', 'COMPLETED', 'EXPIRED', 'CANCELLED')
    );

CREATE TABLE assistant_wizard_role_items (
    wizard_session_id BIGINT UNSIGNED NOT NULL COMMENT '所属向导会话',
    item_type VARCHAR(32) NOT NULL COMMENT '能力、排除任务或需询问事项',
    sort_order INT UNSIGNED NOT NULL COMMENT '展示顺序',
    item_text VARCHAR(500) NOT NULL COMMENT '条目内容',
    PRIMARY KEY (wizard_session_id, item_type, sort_order),
    CONSTRAINT fk_assistant_wizard_role_items_session
        FOREIGN KEY (wizard_session_id) REFERENCES assistant_wizard_sessions (id)
        ON DELETE CASCADE,
    CONSTRAINT ck_assistant_wizard_role_items_type CHECK (
        item_type IN ('CAPABLE_TASK', 'EXCLUDED_TASK', 'QUESTION')
    )
) ENGINE=InnoDB COMMENT='创建向导结构化角色条目草稿';

CREATE TABLE assistant_wizard_role_examples (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    wizard_session_id BIGINT UNSIGNED NOT NULL COMMENT '所属向导会话',
    user_message VARCHAR(2000) NOT NULL COMMENT '用户示例消息',
    assistant_reply VARCHAR(5000) NOT NULL COMMENT '助手示例回复',
    sort_order INT UNSIGNED NOT NULL COMMENT '展示顺序',
    PRIMARY KEY (id),
    UNIQUE KEY uk_assistant_wizard_role_examples_order
        (wizard_session_id, sort_order),
    CONSTRAINT fk_assistant_wizard_role_examples_session
        FOREIGN KEY (wizard_session_id) REFERENCES assistant_wizard_sessions (id)
        ON DELETE CASCADE
) ENGINE=InnoDB COMMENT='创建向导角色对话示例草稿';

CREATE TABLE assistant_wizard_ai_calls (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外调用编号',
    wizard_session_id BIGINT UNSIGNED NOT NULL COMMENT '所属向导会话',
    attempt_number INT UNSIGNED NOT NULL COMMENT '本次回复内尝试序号',
    connection_version_id BIGINT UNSIGNED NULL COMMENT '实际连接配置版本',
    model_id BIGINT UNSIGNED NULL COMMENT '实际模型版本',
    provider_request_id VARCHAR(255) NULL COMMENT '供应商请求编号',
    input_units BIGINT UNSIGNED NULL COMMENT '供应商返回输入单位',
    output_units BIGINT UNSIGNED NULL COMMENT '供应商返回输出单位',
    latency_ms BIGINT UNSIGNED NULL COMMENT '调用耗时毫秒',
    succeeded BOOLEAN NOT NULL COMMENT '调用是否成功',
    result_code VARCHAR(64) NOT NULL COMMENT '归一化结果码',
    occurred_at DATETIME(3) NOT NULL COMMENT '调用发生时间',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_assistant_wizard_ai_calls_public_id (public_id),
    KEY idx_assistant_wizard_ai_calls_session_time
        (wizard_session_id, occurred_at, id),
    CONSTRAINT fk_assistant_wizard_ai_calls_session
        FOREIGN KEY (wizard_session_id) REFERENCES assistant_wizard_sessions (id),
    CONSTRAINT fk_assistant_wizard_ai_calls_connection
        FOREIGN KEY (connection_version_id) REFERENCES ai_service_connection_versions (id),
    CONSTRAINT fk_assistant_wizard_ai_calls_model
        FOREIGN KEY (model_id) REFERENCES ai_models (id)
) ENGINE=InnoDB COMMENT='创建向导真实 AI 调用尝试记录';
