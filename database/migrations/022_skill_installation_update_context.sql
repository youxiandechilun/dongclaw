-- 为已安装 Skill 的版本更新保留旧版本和取消恢复上下文。
USE dongclaw;

ALTER TABLE skill_installations
    ADD COLUMN pending_skill_version_id BIGINT UNSIGNED NULL
        COMMENT '更新过程中待写入的新版本' AFTER skill_version_id,
    ADD COLUMN resume_status VARCHAR(32) NULL
        COMMENT '更新取消时恢复的活动状态' AFTER pending_skill_version_id,
    ADD KEY idx_skill_installations_pending_version (pending_skill_version_id),
    ADD CONSTRAINT fk_skill_installations_pending_version
        FOREIGN KEY (pending_skill_version_id) REFERENCES skill_versions (id),
    ADD CONSTRAINT ck_skill_installations_resume_status CHECK (
        resume_status IS NULL OR resume_status IN ('ACTIVE', 'DISABLED')
    );
