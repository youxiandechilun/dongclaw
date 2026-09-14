-- 建立客户端版本验证、协议版本和公告发布所需结构。
USE dongclaw;

ALTER TABLE client_releases
    ADD COLUMN public_id CHAR(26) NULL COMMENT '对外版本编号' AFTER id,
    ADD COLUMN status VARCHAR(32) NOT NULL DEFAULT 'DRAFT' COMMENT '版本状态' AFTER channel,
    ADD COLUMN release_notes TEXT NOT NULL COMMENT '更新说明' AFTER minimum_version,
    ADD COLUMN package_size BIGINT UNSIGNED NOT NULL COMMENT '更新包字节数' AFTER package_url,
    ADD COLUMN signature_algorithm VARCHAR(32) NOT NULL COMMENT '签名算法' AFTER package_sha256,
    ADD COLUMN signing_public_key TEXT NOT NULL COMMENT '签名公钥' AFTER signature_algorithm,
    ADD COLUMN signature_status VARCHAR(32) NOT NULL DEFAULT 'NOT_VERIFIED'
        COMMENT '签名验证状态' AFTER signature_text,
    ADD COLUMN official_skill_version VARCHAR(32) NOT NULL
        COMMENT '兼容官方 Skill 版本' AFTER mandatory,
    ADD COLUMN skill_package_format_version VARCHAR(32) NOT NULL
        COMMENT '兼容 Skill 包格式版本' AFTER official_skill_version,
    ADD COLUMN verified_at DATETIME(3) NULL COMMENT '验证时间' AFTER skill_package_format_version,
    ADD COLUMN paused_at DATETIME(3) NULL COMMENT '暂停时间' AFTER published_at,
    ADD COLUMN created_by BIGINT UNSIGNED NULL COMMENT '创建管理员' AFTER paused_at,
    ADD COLUMN lock_version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本' AFTER created_by,
    MODIFY COLUMN published_at DATETIME(3) NULL,
    ADD UNIQUE KEY uk_client_releases_public_id (public_id),
    ADD KEY idx_client_releases_status_created (status, created_at),
    ADD CONSTRAINT fk_client_releases_creator FOREIGN KEY (created_by) REFERENCES administrators (id),
    ADD CONSTRAINT ck_client_releases_status CHECK (
        status IN ('DRAFT', 'VERIFYING', 'READY_TO_PUBLISH', 'PUBLISHED', 'PAUSED', 'REVOKED')
    ),
    ADD CONSTRAINT ck_client_releases_signature_status CHECK (
        signature_status IN ('NOT_VERIFIED', 'VERIFYING', 'VERIFIED', 'INVALID')
    );

CREATE TABLE client_release_components (
    release_id BIGINT UNSIGNED NOT NULL COMMENT '客户端版本',
    component_name VARCHAR(64) NOT NULL COMMENT '组件名',
    component_version VARCHAR(32) NOT NULL COMMENT '组件版本',
    PRIMARY KEY (release_id, component_name),
    CONSTRAINT fk_client_release_components_release
        FOREIGN KEY (release_id) REFERENCES client_releases (id) ON DELETE CASCADE
) ENGINE=InnoDB COMMENT='客户端内置组件版本快照';

CREATE TABLE legal_documents (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外协议版本编号',
    document_key VARCHAR(64) NOT NULL COMMENT '客户端稳定文档键',
    document_type VARCHAR(32) NOT NULL COMMENT '协议类型',
    document_version VARCHAR(64) NOT NULL COMMENT '业务版本号',
    title VARCHAR(200) NOT NULL COMMENT '标题',
    summary VARCHAR(1000) NOT NULL COMMENT '摘要',
    body_html MEDIUMTEXT NOT NULL COMMENT '受控 HTML 正文',
    requires_reconfirmation BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否要求现有用户重新确认',
    minimum_client_version VARCHAR(32) NULL COMMENT '最低适用客户端版本',
    audience VARCHAR(32) NOT NULL DEFAULT 'ALL_USERS' COMMENT '适用用户范围',
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT' COMMENT '版本状态',
    effective_at DATETIME(3) NULL COMMENT '生效时间',
    published_at DATETIME(3) NULL COMMENT '发布时间',
    superseded_at DATETIME(3) NULL COMMENT '被替代时间',
    created_by BIGINT UNSIGNED NOT NULL COMMENT '创建管理员',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    active_document_key VARCHAR(64) GENERATED ALWAYS AS (
        CASE WHEN status = 'PUBLISHED' THEN document_key ELSE NULL END
    ) STORED COMMENT '当前生效文档唯一键',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_legal_documents_public_id (public_id),
    UNIQUE KEY uk_legal_documents_key_version (document_key, document_version),
    UNIQUE KEY uk_legal_documents_active (active_document_key),
    KEY idx_legal_documents_status_created (status, created_at),
    CONSTRAINT fk_legal_documents_creator FOREIGN KEY (created_by) REFERENCES administrators (id),
    CONSTRAINT ck_legal_documents_type CHECK (
        document_type IN ('USER_AGREEMENT', 'PRIVACY_POLICY', 'RECHARGE_REFUND_RULE')
    ),
    CONSTRAINT ck_legal_documents_audience CHECK (
        audience IN ('ALL_USERS', 'NEW_USERS', 'EXISTING_USERS')
    ),
    CONSTRAINT ck_legal_documents_status CHECK (
        status IN ('DRAFT', 'READY_TO_PUBLISH', 'PUBLISHED', 'SUPERSEDED')
    )
) ENGINE=InnoDB COMMENT='不可变协议文档版本';

CREATE TABLE client_announcements (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外公告编号',
    announcement_type VARCHAR(32) NOT NULL COMMENT '公告或维护通知',
    title VARCHAR(200) NOT NULL COMMENT '标题',
    body TEXT NOT NULL COMMENT '公告正文',
    audience VARCHAR(32) NOT NULL DEFAULT 'ALL_USERS' COMMENT '展示范围',
    requires_acknowledgement BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否需要用户确认',
    minimum_client_version VARCHAR(32) NULL COMMENT '最低适用客户端版本',
    display_starts_at DATETIME(3) NOT NULL COMMENT '展示开始时间',
    display_ends_at DATETIME(3) NULL COMMENT '展示结束时间',
    expected_reach BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '发布前预计触达用户数',
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT' COMMENT '公告状态',
    published_at DATETIME(3) NULL COMMENT '发布时间',
    stopped_at DATETIME(3) NULL COMMENT '停止时间',
    created_by BIGINT UNSIGNED NOT NULL COMMENT '创建管理员',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_client_announcements_public_id (public_id),
    KEY idx_client_announcements_display (status, display_starts_at, display_ends_at),
    CONSTRAINT fk_client_announcements_creator FOREIGN KEY (created_by) REFERENCES administrators (id),
    CONSTRAINT ck_client_announcements_type CHECK (
        announcement_type IN ('GENERAL', 'MAINTENANCE')
    ),
    CONSTRAINT ck_client_announcements_audience CHECK (
        audience IN ('ALL_USERS', 'NEW_USERS', 'EXISTING_USERS')
    ),
    CONSTRAINT ck_client_announcements_status CHECK (
        status IN ('DRAFT', 'PUBLISHED', 'STOPPED')
    ),
    CONSTRAINT ck_client_announcements_window CHECK (
        display_ends_at IS NULL OR display_ends_at > display_starts_at
    )
) ENGINE=InnoDB COMMENT='客户端公告和维护通知';

CREATE TABLE announcement_acknowledgements (
    announcement_id BIGINT UNSIGNED NOT NULL COMMENT '公告',
    user_id BIGINT UNSIGNED NOT NULL COMMENT '确认用户',
    acknowledged_at DATETIME(3) NOT NULL COMMENT '确认时间',
    PRIMARY KEY (announcement_id, user_id),
    CONSTRAINT fk_announcement_acknowledgements_announcement
        FOREIGN KEY (announcement_id) REFERENCES client_announcements (id),
    CONSTRAINT fk_announcement_acknowledgements_user
        FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB COMMENT='需确认公告的用户确认记录';
