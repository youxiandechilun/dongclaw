-- 保存管理员随官方 dong虾 配置上传的多个内置 Skill，按配置版本隔离。
USE dongclaw;

CREATE TABLE official_assistant_builtin_skills (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    assistant_version_id BIGINT UNSIGNED NOT NULL COMMENT '官方助手配置版本内部主键',
    skill_order INT UNSIGNED NOT NULL COMMENT 'Skill 展示与执行顺序',
    name VARCHAR(64) NOT NULL COMMENT 'Skill 名称',
    description VARCHAR(255) NOT NULL COMMENT 'Skill 说明',
    instruction MEDIUMTEXT NOT NULL COMMENT 'Skill 指令正文',
    source_sha256 CHAR(64) NOT NULL COMMENT '原始 SKILL.md 摘要',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_official_builtin_skill_order (assistant_version_id, skill_order),
    UNIQUE KEY uk_official_builtin_skill_source (assistant_version_id, source_sha256),
    CONSTRAINT fk_official_builtin_skill_version
        FOREIGN KEY (assistant_version_id) REFERENCES official_assistant_versions (id)
) ENGINE=InnoDB COMMENT='官方 dong虾 配置版本内置 Skill';
