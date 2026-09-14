-- 为自定义 dong虾补充运行时路由、开场语以及会话任务的角色版本快照。
USE dongclaw;

ALTER TABLE custom_assistant_creation_settings
    ADD COLUMN runtime_scene_route_id BIGINT UNSIGNED NULL
        COMMENT '自定义 dong虾默认文本任务场景路由' AFTER billing_rule_id,
    ADD COLUMN runtime_billing_rule_id BIGINT UNSIGNED NULL
        COMMENT '自定义 dong虾默认文本任务积分规则' AFTER runtime_scene_route_id,
    ADD CONSTRAINT fk_custom_creation_settings_runtime_route
        FOREIGN KEY (runtime_scene_route_id) REFERENCES ai_scene_routes (id),
    ADD CONSTRAINT fk_custom_creation_settings_runtime_billing
        FOREIGN KEY (runtime_billing_rule_id) REFERENCES point_billing_rules (id);

ALTER TABLE assistant_wizard_sessions
    ADD COLUMN runtime_scene_code VARCHAR(64) NULL
        COMMENT '创建时默认任务场景代码快照' AFTER request_timeout_seconds,
    ADD COLUMN runtime_billing_rule_key VARCHAR(64) NULL
        COMMENT '创建时默认任务积分规则键快照' AFTER runtime_scene_code,
    ADD COLUMN draft_greeting VARCHAR(500) NULL
        COMMENT 'AI 生成的会话开场语草稿' AFTER draft_role_instruction;

ALTER TABLE custom_assistants
    ADD COLUMN runtime_scene_code VARCHAR(64) NULL
        COMMENT '默认文本任务场景代码' AFTER avatar_resource_id,
    ADD COLUMN runtime_billing_rule_key VARCHAR(64) NULL
        COMMENT '默认文本任务积分规则键' AFTER runtime_scene_code;

ALTER TABLE custom_assistant_role_versions
    ADD COLUMN greeting VARCHAR(500) NULL
        COMMENT '该角色版本的会话开场语' AFTER workflow_preference;

ALTER TABLE ai_tasks
    ADD COLUMN custom_assistant_role_version_id BIGINT UNSIGNED NULL
        COMMENT '自定义助手角色版本快照' AFTER assistant_version_id,
    ADD KEY idx_ai_tasks_custom_role_version (custom_assistant_role_version_id),
    ADD CONSTRAINT fk_ai_tasks_custom_role_version
        FOREIGN KEY (custom_assistant_role_version_id)
        REFERENCES custom_assistant_role_versions (id),
    ADD CONSTRAINT ck_ai_tasks_assistant_version_context CHECK (
        (assistant_type IS NULL
            AND assistant_version_id IS NULL
            AND custom_assistant_role_version_id IS NULL)
        OR (assistant_type = 'OFFICIAL'
            AND assistant_version_id IS NOT NULL
            AND custom_assistant_role_version_id IS NULL)
        OR (assistant_type = 'CUSTOM'
            AND assistant_version_id IS NULL
            AND custom_assistant_role_version_id IS NOT NULL)
    );
