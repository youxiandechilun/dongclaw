-- 为一次选择多只自定义助手的 Skill 安装请求增加批次上下文。
USE dongclaw;

CREATE TABLE skill_installation_batches (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外安装批次编号',
    user_id BIGINT UNSIGNED NOT NULL COMMENT '用户内部主键',
    skill_id BIGINT UNSIGNED NOT NULL COMMENT 'Skill 内部主键',
    skill_version_id BIGINT UNSIGNED NOT NULL COMMENT '安装版本内部主键',
    status VARCHAR(32) NOT NULL DEFAULT 'RUNNING' COMMENT '批次状态',
    idempotency_key_hash CHAR(64) NOT NULL COMMENT '用户内幂等摘要',
    request_fingerprint CHAR(64) NOT NULL COMMENT '请求指纹',
    failure_reason VARCHAR(255) NULL COMMENT '安全失败摘要',
    completed_at DATETIME(3) NULL COMMENT '完成时间',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_skill_installation_batches_public_id (public_id),
    UNIQUE KEY uk_skill_installation_batches_idempotency (user_id, idempotency_key_hash),
    KEY idx_skill_installation_batches_user_status (user_id, status, updated_at),
    CONSTRAINT fk_skill_installation_batches_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_skill_installation_batches_skill FOREIGN KEY (skill_id) REFERENCES skills (id),
    CONSTRAINT fk_skill_installation_batches_version
        FOREIGN KEY (skill_version_id) REFERENCES skill_versions (id),
    CONSTRAINT ck_skill_installation_batches_status CHECK (
        status IN ('RUNNING', 'SUCCEEDED', 'FAILED', 'CANCELLED')
    )
) ENGINE=InnoDB COMMENT='Skill 多助手安装批次';

ALTER TABLE skill_installations
    DROP INDEX uk_skill_installations_idempotency,
    MODIFY COLUMN idempotency_key_hash CHAR(64) NULL COMMENT '旧版逐项幂等摘要',
    MODIFY COLUMN request_fingerprint CHAR(64) NULL COMMENT '旧版逐项请求指纹',
    ADD COLUMN batch_id BIGINT UNSIGNED NULL AFTER public_id,
    ADD KEY idx_skill_installations_batch (batch_id),
    ADD CONSTRAINT fk_skill_installations_batch
        FOREIGN KEY (batch_id) REFERENCES skill_installation_batches (id);
