-- 建立手机聊天渠道版本配置、一次性用户绑定和客户端在线状态。
USE dongclaw;

CREATE TABLE chat_channels (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外渠道编号',
    platform_key VARCHAR(32) NOT NULL COMMENT '平台稳定键',
    created_by BIGINT UNSIGNED NOT NULL COMMENT '创建管理员',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_chat_channels_public_id (public_id),
    UNIQUE KEY uk_chat_channels_platform (platform_key),
    CONSTRAINT fk_chat_channels_creator FOREIGN KEY (created_by) REFERENCES administrators (id),
    CONSTRAINT ck_chat_channels_platform CHECK (
        platform_key IN ('FEISHU', 'DINGTALK', 'QQ', 'WECHAT_OFFICIAL', 'WECOM')
    )
) ENGINE=InnoDB COMMENT='手机聊天平台逻辑渠道';

CREATE TABLE chat_channel_versions (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外配置版本编号',
    channel_id BIGINT UNSIGNED NOT NULL COMMENT '逻辑渠道',
    configuration_version BIGINT UNSIGNED NOT NULL COMMENT '配置版本',
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT' COMMENT '版本状态',
    name VARCHAR(64) NOT NULL COMMENT '渠道显示名',
    environment VARCHAR(16) NOT NULL COMMENT '沙箱或生产',
    icon_url VARCHAR(1024) NULL COMMENT '渠道图标地址',
    external_identifier VARCHAR(255) NOT NULL COMMENT 'AppID 等非敏感标识',
    credential_id BIGINT UNSIGNED NOT NULL COMMENT '接入服务凭据引用',
    gateway_base_url VARCHAR(1024) NOT NULL COMMENT '官方渠道接入服务地址',
    callback_path VARCHAR(255) NOT NULL COMMENT '接入服务回调路径',
    allow_private_chat BOOLEAN NOT NULL DEFAULT TRUE COMMENT '允许私聊',
    allow_group_chat BOOLEAN NOT NULL DEFAULT FALSE COMMENT '允许群聊',
    rate_limit_per_minute INT UNSIGNED NOT NULL COMMENT '每分钟请求上限',
    validation_status VARCHAR(32) NOT NULL DEFAULT 'NOT_VALIDATED' COMMENT '真实校验状态',
    validation_error_code VARCHAR(64) NULL COMMENT '最近校验错误类型',
    last_validated_at DATETIME(3) NULL COMMENT '最近真实校验时间',
    published_at DATETIME(3) NULL COMMENT '发布时间',
    disabled_at DATETIME(3) NULL COMMENT '停用时间',
    created_by BIGINT UNSIGNED NOT NULL COMMENT '创建管理员',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    active_channel_id BIGINT UNSIGNED GENERATED ALWAYS AS (
        CASE WHEN status = 'ACTIVE' THEN channel_id ELSE NULL END
    ) STORED COMMENT '生效配置唯一键',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_chat_channel_versions_public_id (public_id),
    UNIQUE KEY uk_chat_channel_versions_number (channel_id, configuration_version),
    UNIQUE KEY uk_chat_channel_versions_active (active_channel_id),
    KEY idx_chat_channel_versions_status_updated (status, updated_at),
    CONSTRAINT fk_chat_channel_versions_channel FOREIGN KEY (channel_id) REFERENCES chat_channels (id),
    CONSTRAINT fk_chat_channel_versions_credential FOREIGN KEY (credential_id) REFERENCES security_credentials (id),
    CONSTRAINT fk_chat_channel_versions_creator FOREIGN KEY (created_by) REFERENCES administrators (id),
    CONSTRAINT ck_chat_channel_versions_status CHECK (
        status IN ('DRAFT', 'VALIDATING', 'READY_TO_PUBLISH', 'ACTIVE', 'HISTORICAL', 'DISABLED', 'ERROR')
    ),
    CONSTRAINT ck_chat_channel_versions_environment CHECK (environment IN ('SANDBOX', 'PRODUCTION')),
    CONSTRAINT ck_chat_channel_versions_validation CHECK (
        validation_status IN ('NOT_VALIDATED', 'VALIDATING', 'PASSED', 'FAILED')
    ),
    CONSTRAINT ck_chat_channel_versions_scope CHECK (allow_private_chat OR allow_group_chat),
    CONSTRAINT ck_chat_channel_versions_rate CHECK (rate_limit_per_minute BETWEEN 1 AND 10000)
) ENGINE=InnoDB COMMENT='版本化手机聊天渠道配置';

CREATE TABLE chat_channel_permissions (
    channel_version_id BIGINT UNSIGNED NOT NULL COMMENT '渠道配置版本',
    permission_key VARCHAR(64) NOT NULL COMMENT '权限稳定键',
    permission_label VARCHAR(100) NOT NULL COMMENT '权限说明',
    PRIMARY KEY (channel_version_id, permission_key),
    CONSTRAINT fk_chat_channel_permissions_version
        FOREIGN KEY (channel_version_id) REFERENCES chat_channel_versions (id) ON DELETE CASCADE
) ENGINE=InnoDB COMMENT='手机聊天渠道消息权限';

CREATE TABLE chat_binding_sessions (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外绑定会话编号',
    user_id BIGINT UNSIGNED NOT NULL COMMENT '发起用户',
    channel_id BIGINT UNSIGNED NOT NULL COMMENT '绑定渠道',
    channel_version_id BIGINT UNSIGNED NOT NULL COMMENT '渠道版本快照',
    token_hash CHAR(64) NOT NULL COMMENT '一次性二维码令牌摘要',
    idempotency_key_hash CHAR(64) NOT NULL COMMENT '创建幂等键摘要',
    request_fingerprint CHAR(64) NOT NULL COMMENT '创建请求指纹',
    status VARCHAR(32) NOT NULL DEFAULT 'WAITING_SCAN' COMMENT '绑定状态',
    platform_identity_hash CHAR(64) NULL COMMENT '平台身份不可逆摘要',
    masked_nickname VARCHAR(100) NULL COMMENT '脱敏昵称',
    masked_account_tail VARCHAR(32) NULL COMMENT '脱敏账号尾号',
    platform_avatar_url VARCHAR(1024) NULL COMMENT '平台头像地址',
    failure_code VARCHAR(64) NULL COMMENT '失败类型',
    expires_at DATETIME(3) NOT NULL COMMENT '二维码到期时间',
    scanned_at DATETIME(3) NULL COMMENT '扫码时间',
    confirmed_at DATETIME(3) NULL COMMENT '客户端确认时间',
    completed_at DATETIME(3) NULL COMMENT '终态时间',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_chat_binding_sessions_public_id (public_id),
    UNIQUE KEY uk_chat_binding_sessions_token (token_hash),
    UNIQUE KEY uk_chat_binding_sessions_idempotency (user_id, idempotency_key_hash),
    KEY idx_chat_binding_sessions_expiry (status, expires_at),
    CONSTRAINT fk_chat_binding_sessions_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_chat_binding_sessions_channel FOREIGN KEY (channel_id) REFERENCES chat_channels (id),
    CONSTRAINT fk_chat_binding_sessions_version FOREIGN KEY (channel_version_id) REFERENCES chat_channel_versions (id),
    CONSTRAINT ck_chat_binding_sessions_status CHECK (
        status IN ('WAITING_SCAN', 'SCANNED', 'WAITING_CONFIRMATION', 'BOUND', 'EXPIRED', 'CANCELLED', 'FAILED')
    )
) ENGINE=InnoDB COMMENT='客户端一次性手机渠道绑定会话';

CREATE TABLE chat_bindings (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外绑定编号',
    user_id BIGINT UNSIGNED NOT NULL COMMENT '所属用户',
    channel_id BIGINT UNSIGNED NOT NULL COMMENT '所属渠道',
    binding_session_id BIGINT UNSIGNED NOT NULL COMMENT '来源一次性会话',
    platform_identity_hash CHAR(64) NOT NULL COMMENT '平台身份不可逆摘要',
    masked_identity VARCHAR(100) NOT NULL COMMENT '脱敏平台身份',
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE' COMMENT '绑定状态',
    risk_status VARCHAR(32) NOT NULL DEFAULT 'NORMAL' COMMENT '风险状态',
    last_used_at DATETIME(3) NULL COMMENT '最近使用时间',
    revoked_at DATETIME(3) NULL COMMENT '撤销时间',
    revoked_by_type VARCHAR(16) NULL COMMENT '用户或管理员撤销',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    active_user_id BIGINT UNSIGNED GENERATED ALWAYS AS (
        CASE WHEN status = 'ACTIVE' THEN user_id ELSE NULL END
    ) STORED COMMENT '用户当前绑定唯一键',
    active_platform_identity_hash CHAR(64) GENERATED ALWAYS AS (
        CASE WHEN status = 'ACTIVE' THEN platform_identity_hash ELSE NULL END
    ) STORED COMMENT '平台身份当前绑定唯一键',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '绑定时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_chat_bindings_public_id (public_id),
    UNIQUE KEY uk_chat_bindings_session (binding_session_id),
    UNIQUE KEY uk_chat_bindings_user_active (channel_id, active_user_id),
    UNIQUE KEY uk_chat_bindings_identity_active (channel_id, active_platform_identity_hash),
    KEY idx_chat_bindings_status_used (status, last_used_at),
    CONSTRAINT fk_chat_bindings_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_chat_bindings_channel FOREIGN KEY (channel_id) REFERENCES chat_channels (id),
    CONSTRAINT fk_chat_bindings_session FOREIGN KEY (binding_session_id) REFERENCES chat_binding_sessions (id),
    CONSTRAINT ck_chat_bindings_status CHECK (status IN ('ACTIVE', 'REVOKED')),
    CONSTRAINT ck_chat_bindings_risk CHECK (risk_status IN ('NORMAL', 'REVIEW', 'BLOCKED')),
    CONSTRAINT ck_chat_bindings_revoker CHECK (revoked_by_type IS NULL OR revoked_by_type IN ('USER', 'ADMIN'))
) ENGINE=InnoDB COMMENT='脱敏手机聊天平台身份绑定';

CREATE TABLE chat_channel_events (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外事件编号',
    channel_id BIGINT UNSIGNED NOT NULL COMMENT '所属渠道',
    platform_event_id_hash CHAR(64) NOT NULL COMMENT '平台事件编号摘要',
    event_type VARCHAR(32) NOT NULL COMMENT '规范化事件类型',
    processing_status VARCHAR(32) NOT NULL DEFAULT 'PROCESSING' COMMENT '处理状态',
    result_code VARCHAR(64) NULL COMMENT '处理结果类型',
    occurred_at DATETIME(3) NOT NULL COMMENT '平台事件时间',
    completed_at DATETIME(3) NULL COMMENT '处理完成时间',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '接收时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_chat_channel_events_public_id (public_id),
    UNIQUE KEY uk_chat_channel_events_platform (channel_id, platform_event_id_hash),
    CONSTRAINT fk_chat_channel_events_channel FOREIGN KEY (channel_id) REFERENCES chat_channels (id),
    CONSTRAINT ck_chat_channel_events_status CHECK (processing_status IN ('PROCESSING', 'SUCCEEDED', 'FAILED'))
) ENGINE=InnoDB COMMENT='手机聊天渠道规范化事件去重';

CREATE TABLE client_presence_sessions (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外在线会话编号',
    user_id BIGINT UNSIGNED NOT NULL COMMENT '所属用户',
    device_id BIGINT UNSIGNED NOT NULL COMMENT '在线 U 盘设备',
    connection_token_hash CHAR(64) NOT NULL COMMENT '连接令牌摘要',
    client_version VARCHAR(32) NOT NULL COMMENT '客户端版本',
    self_check_passed BOOLEAN NOT NULL COMMENT '完整性自检结果',
    status VARCHAR(16) NOT NULL DEFAULT 'ONLINE' COMMENT '在线状态',
    last_heartbeat_at DATETIME(3) NOT NULL COMMENT '最近心跳',
    expires_at DATETIME(3) NOT NULL COMMENT '在线状态到期时间',
    disconnected_at DATETIME(3) NULL COMMENT '断开时间',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    active_user_id BIGINT UNSIGNED GENERATED ALWAYS AS (
        CASE WHEN status = 'ONLINE' THEN user_id ELSE NULL END
    ) STORED COMMENT '用户当前在线会话唯一键',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_client_presence_public_id (public_id),
    UNIQUE KEY uk_client_presence_token (connection_token_hash),
    UNIQUE KEY uk_client_presence_user_active (active_user_id),
    KEY idx_client_presence_expiry (status, expires_at),
    CONSTRAINT fk_client_presence_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_client_presence_device FOREIGN KEY (device_id) REFERENCES usb_devices (id),
    CONSTRAINT ck_client_presence_status CHECK (status IN ('ONLINE', 'OFFLINE'))
) ENGINE=InnoDB COMMENT='Windows 客户端在线心跳会话';
