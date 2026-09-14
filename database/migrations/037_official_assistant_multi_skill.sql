-- 允许用户把多个已签名 Skill 安装到官方或自定义 dong虾。
USE dongclaw;

ALTER TABLE skill_installations
    ADD COLUMN assistant_type VARCHAR(16) NOT NULL DEFAULT 'CUSTOM'
        COMMENT '安装目标类型' AFTER user_id,
    ADD COLUMN official_assistant_id BIGINT UNSIGNED NULL
        COMMENT '目标官方助手' AFTER assistant_type,
    MODIFY COLUMN custom_assistant_id BIGINT UNSIGNED NULL
        COMMENT '目标自定义助手',
    ADD COLUMN assistant_target_key VARCHAR(64)
        GENERATED ALWAYS AS (
            CONCAT(assistant_type, ':',
                COALESCE(custom_assistant_id, official_assistant_id))
        ) STORED COMMENT '用户内统一助手目标键'
        AFTER custom_assistant_id,
    DROP INDEX uk_skill_installations_active,
    ADD KEY idx_skill_installations_custom (custom_assistant_id),
    ADD UNIQUE KEY uk_skill_installations_target_active (
        user_id, assistant_target_key, skill_id, active_installation
    ),
    ADD KEY idx_skill_installations_official (official_assistant_id),
    ADD CONSTRAINT fk_skill_installations_official
        FOREIGN KEY (official_assistant_id) REFERENCES official_assistants (id),
    ADD CONSTRAINT ck_skill_installations_target CHECK (
        (assistant_type = 'CUSTOM'
            AND custom_assistant_id IS NOT NULL
            AND official_assistant_id IS NULL)
        OR
        (assistant_type = 'OFFICIAL'
            AND official_assistant_id IS NOT NULL
            AND custom_assistant_id IS NULL)
    );
