-- 为每个 AI 任务快照记录创建时已启用的多个 Skill 指令。
USE dongclaw;

CREATE TABLE ai_task_skill_contexts (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    task_id BIGINT UNSIGNED NOT NULL COMMENT 'AI 任务内部主键',
    installation_id BIGINT UNSIGNED NOT NULL COMMENT 'Skill 安装记录',
    skill_version_id BIGINT UNSIGNED NOT NULL COMMENT '执行时 Skill 版本',
    skill_name VARCHAR(100) NOT NULL COMMENT '执行时名称快照',
    semantic_version VARCHAR(32) NOT NULL COMMENT '执行时版本快照',
    instruction MEDIUMTEXT NOT NULL COMMENT 'SKILL.md 指令快照',
    instruction_sha256 CHAR(64) NOT NULL COMMENT '指令 SHA-256',
    sort_order INT UNSIGNED NOT NULL COMMENT '稳定拼接顺序',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_ai_task_skill_context (task_id, installation_id),
    UNIQUE KEY uk_ai_task_skill_order (task_id, sort_order),
    CONSTRAINT fk_ai_task_skill_task FOREIGN KEY (task_id) REFERENCES ai_tasks (id),
    CONSTRAINT fk_ai_task_skill_installation
        FOREIGN KEY (installation_id) REFERENCES skill_installations (id),
    CONSTRAINT fk_ai_task_skill_version
        FOREIGN KEY (skill_version_id) REFERENCES skill_versions (id)
) ENGINE=InnoDB COMMENT='AI 任务多 Skill 指令快照';
