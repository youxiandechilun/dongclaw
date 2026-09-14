-- 建立用户登录配置、个人会话、协议接受记录与微信扫码登录会话，并补齐用户资料字段。
USE dongclaw;

ALTER TABLE users
    MODIFY COLUMN password_hash VARCHAR(255) NULL,
    ADD COLUMN nickname VARCHAR(64) NULL COMMENT '用户昵称' AFTER password_hash,
    ADD COLUMN avatar_resource_public_id CHAR(26) NULL COMMENT '头像资源对外编号' AFTER nickname,
    ADD COLUMN wechat_open_id VARCHAR(128) NULL COMMENT '微信开放平台 OpenID' AFTER avatar_resource_public_id,
    ADD COLUMN wechat_union_id VARCHAR(128) NULL COMMENT '微信开放平台 UnionID' AFTER wechat_open_id,
    ADD COLUMN profile_completed BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否已补充注册资料' AFTER wechat_union_id,
    ADD COLUMN last_login_at DATETIME(3) NULL COMMENT '最近登录时间' AFTER last_active_at,
    ADD UNIQUE KEY uk_users_wechat_open_id (wechat_open_id),
    ADD UNIQUE KEY uk_users_wechat_union_id (wechat_union_id);

CREATE TABLE user_auth_configurations (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外配置编号',
    configuration_version BIGINT UNSIGNED NOT NULL COMMENT '配置版本',
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT' COMMENT '配置状态',
    registration_enabled BOOLEAN NOT NULL COMMENT '是否允许注册',
    login_enabled BOOLEAN NOT NULL COMMENT '是否允许登录',
    sms_enabled BOOLEAN NOT NULL COMMENT '是否启用手机号验证码',
    wechat_enabled BOOLEAN NOT NULL COMMENT '是否启用微信扫码',
    default_method VARCHAR(32) NOT NULL COMMENT '默认登录方式',
    allow_method_switch BOOLEAN NOT NULL COMMENT '是否允许切换登录方式',
    auto_register_phone BOOLEAN NOT NULL COMMENT '手机号首次验证是否自动注册',
    auto_register_wechat BOOLEAN NOT NULL COMMENT '微信首次登录是否自动注册',
    wechat_app_id VARCHAR(128) NULL COMMENT '微信开放平台 AppID',
    wechat_credential_public_id CHAR(26) NULL COMMENT '微信 AppSecret 安全凭据编号',
    wechat_callback_uri VARCHAR(1024) NULL COMMENT '微信授权回调地址',
    access_token_seconds INT UNSIGNED NOT NULL COMMENT '访问令牌有效秒数',
    refresh_token_seconds INT UNSIGNED NOT NULL COMMENT '刷新令牌有效秒数',
    max_active_sessions INT UNSIGNED NOT NULL COMMENT '单用户最大活跃会话数',
    inactive_session_seconds INT UNSIGNED NOT NULL COMMENT '长期未使用会话失效秒数',
    last_validation_code VARCHAR(128) NULL COMMENT '最近校验结果码',
    last_validation_message VARCHAR(255) NULL COMMENT '最近校验结果摘要',
    last_validated_at DATETIME(3) NULL COMMENT '最近校验时间',
    published_at DATETIME(3) NULL COMMENT '发布时间',
    disabled_at DATETIME(3) NULL COMMENT '停用时间',
    created_by BIGINT UNSIGNED NOT NULL COMMENT '创建管理员内部主键',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_auth_configurations_public_id (public_id),
    UNIQUE KEY uk_user_auth_configurations_version (configuration_version),
    KEY idx_user_auth_configurations_status (status, updated_at),
    CONSTRAINT fk_user_auth_configurations_creator
        FOREIGN KEY (created_by) REFERENCES administrators (id)
) ENGINE=InnoDB COMMENT='用户注册与登录配置版本';

CREATE TABLE user_auth_required_agreements (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外要求编号',
    configuration_id BIGINT UNSIGNED NOT NULL COMMENT '用户登录配置内部主键',
    document_key VARCHAR(64) NOT NULL COMMENT '协议文档键',
    document_version VARCHAR(64) NOT NULL COMMENT '要求接受的协议版本',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_auth_required_agreements_public_id (public_id),
    UNIQUE KEY uk_user_auth_required_agreements_document
        (configuration_id, document_key),
    CONSTRAINT fk_user_auth_required_agreements_configuration
        FOREIGN KEY (configuration_id) REFERENCES user_auth_configurations (id)
) ENGINE=InnoDB COMMENT='登录配置要求的协议版本';

CREATE TABLE user_sessions (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外会话编号',
    user_id BIGINT UNSIGNED NOT NULL COMMENT '用户内部主键',
    access_token_hash CHAR(64) NOT NULL COMMENT '访问令牌摘要',
    refresh_token_hash CHAR(64) NOT NULL COMMENT '刷新令牌摘要',
    access_expires_at DATETIME(3) NOT NULL COMMENT '访问令牌到期时间',
    refresh_expires_at DATETIME(3) NOT NULL COMMENT '刷新令牌到期时间',
    inactive_expires_at DATETIME(3) NOT NULL COMMENT '长期未使用失效时间',
    client_ip_hash CHAR(64) NOT NULL COMMENT '登录 IP 摘要',
    revoked_at DATETIME(3) NULL COMMENT '会话撤销时间',
    last_used_at DATETIME(3) NOT NULL COMMENT '最近使用时间',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_sessions_public_id (public_id),
    UNIQUE KEY uk_user_sessions_access_hash (access_token_hash),
    UNIQUE KEY uk_user_sessions_refresh_hash (refresh_token_hash),
    KEY idx_user_sessions_user_active (user_id, revoked_at, last_used_at),
    KEY idx_user_sessions_refresh_expires (refresh_expires_at),
    CONSTRAINT fk_user_sessions_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB COMMENT='用户个人登录会话';

CREATE TABLE user_agreement_acceptances (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外接受记录编号',
    user_id BIGINT UNSIGNED NOT NULL COMMENT '用户内部主键',
    document_key VARCHAR(64) NOT NULL COMMENT '协议文档键',
    document_version VARCHAR(64) NOT NULL COMMENT '接受的协议版本',
    accepted_at DATETIME(3) NOT NULL COMMENT '接受时间',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_agreement_acceptances_public_id (public_id),
    UNIQUE KEY uk_user_agreement_acceptances_user_document
        (user_id, document_key, document_version),
    KEY idx_user_agreement_acceptances_user_created (user_id, created_at),
    CONSTRAINT fk_user_agreement_acceptances_user
        FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB COMMENT='用户协议接受记录';

CREATE TABLE wechat_login_sessions (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外扫码会话编号',
    configuration_id BIGINT UNSIGNED NOT NULL COMMENT '用户登录配置内部主键',
    state_hash CHAR(64) NOT NULL COMMENT '微信 OAuth state 摘要',
    status VARCHAR(32) NOT NULL DEFAULT 'WAITING_SCAN' COMMENT '扫码状态',
    wechat_open_id VARCHAR(128) NULL COMMENT '回调取得的 OpenID',
    wechat_union_id VARCHAR(128) NULL COMMENT '回调取得的 UnionID',
    masked_nickname VARCHAR(64) NULL COMMENT '脱敏微信昵称',
    user_id BIGINT UNSIGNED NULL COMMENT '确认后的用户内部主键',
    user_session_id BIGINT UNSIGNED NULL COMMENT '确认后的个人会话内部主键',
    expires_at DATETIME(3) NOT NULL COMMENT '扫码会话到期时间',
    confirmed_at DATETIME(3) NULL COMMENT '微信确认时间',
    delivered_at DATETIME(3) NULL COMMENT '登录结果首次交付时间',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_wechat_login_sessions_public_id (public_id),
    UNIQUE KEY uk_wechat_login_sessions_state_hash (state_hash),
    KEY idx_wechat_login_sessions_status_expires (status, expires_at),
    CONSTRAINT fk_wechat_login_sessions_configuration
        FOREIGN KEY (configuration_id) REFERENCES user_auth_configurations (id),
    CONSTRAINT fk_wechat_login_sessions_user
        FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_wechat_login_sessions_user_session
        FOREIGN KEY (user_session_id) REFERENCES user_sessions (id)
) ENGINE=InnoDB COMMENT='微信扫码登录会话';
