-- 建立版本化安全策略、策略 IP 网段，以及统一的登录与风险事件审计结构。
USE dongclaw;

CREATE TABLE security_policy_versions (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外策略版本编号',
    policy_key VARCHAR(64) NOT NULL COMMENT '策略稳定业务键',
    policy_version BIGINT UNSIGNED NOT NULL COMMENT '同策略版本号',
    policy_type VARCHAR(48) NOT NULL COMMENT '安全策略类型',
    risk_level VARCHAR(16) NOT NULL COMMENT '风险等级',
    subject VARCHAR(128) NOT NULL COMMENT '策略作用对象',
    status VARCHAR(24) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT、PUBLISHED、SUPERSEDED',
    window_seconds INT UNSIGNED NULL COMMENT '统计窗口秒数',
    max_attempts INT UNSIGNED NULL COMMENT '窗口内最大尝试次数',
    lock_seconds INT UNSIGNED NULL COMMENT '命中后的限制秒数',
    amount_threshold_fen BIGINT UNSIGNED NULL COMMENT '金额预警阈值，单位分',
    require_mfa BOOLEAN NULL COMMENT '是否要求双重验证',
    retention_days INT UNSIGNED NULL COMMENT '安全事件保留天数',
    validation_code VARCHAR(64) NOT NULL COMMENT '结构校验结果码',
    validation_message VARCHAR(255) NOT NULL COMMENT '结构校验结果摘要',
    last_validated_at DATETIME(3) NOT NULL COMMENT '最近结构校验时间',
    published_at DATETIME(3) NULL COMMENT '发布时间',
    created_by BIGINT UNSIGNED NOT NULL COMMENT '创建管理员',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    active_policy_key VARCHAR(64)
        GENERATED ALWAYS AS (IF(status = 'PUBLISHED', policy_key, NULL)) STORED,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_security_policy_public_id (public_id),
    UNIQUE KEY uk_security_policy_key_version (policy_key, policy_version),
    UNIQUE KEY uk_security_policy_active (active_policy_key),
    KEY idx_security_policy_status_updated (status, updated_at),
    CONSTRAINT fk_security_policy_creator FOREIGN KEY (created_by) REFERENCES administrators (id),
    CONSTRAINT ck_security_policy_status
        CHECK (status IN ('DRAFT', 'PUBLISHED', 'SUPERSEDED')),
    CONSTRAINT ck_security_policy_risk_level
        CHECK (risk_level IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL'))
) ENGINE=InnoDB COMMENT='版本化安全与风控策略';

CREATE TABLE security_policy_ip_ranges (
    policy_version_id BIGINT UNSIGNED NOT NULL COMMENT '安全策略版本',
    cidr VARCHAR(64) NOT NULL COMMENT '允许或限制的 IPv4、IPv6 CIDR',
    PRIMARY KEY (policy_version_id, cidr),
    CONSTRAINT fk_security_policy_ip_range_version
        FOREIGN KEY (policy_version_id) REFERENCES security_policy_versions (id)
        ON DELETE CASCADE
) ENGINE=InnoDB COMMENT='安全策略 IP 网段';

CREATE TABLE security_login_events (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外事件编号',
    principal_type VARCHAR(16) NOT NULL COMMENT 'ADMINISTRATOR、USER',
    principal_public_id CHAR(26) NULL COMMENT '已识别主体编号',
    authentication_method VARCHAR(32) NOT NULL COMMENT '认证方式',
    outcome VARCHAR(16) NOT NULL COMMENT 'SUCCESS、FAILURE、BLOCKED',
    business_code VARCHAR(64) NOT NULL COMMENT '业务结果码',
    ip_address_masked VARCHAR(64) NOT NULL COMMENT '脱敏来源 IP',
    ip_address_hash CHAR(64) NOT NULL COMMENT '来源 IP 摘要',
    request_id VARCHAR(128) NOT NULL COMMENT '请求追踪编号',
    occurred_at DATETIME(3) NOT NULL COMMENT '事件发生时间',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '写入时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_security_login_event_public_id (public_id),
    KEY idx_security_login_event_occurred (occurred_at, id),
    KEY idx_security_login_event_principal (principal_type, principal_public_id, occurred_at),
    KEY idx_security_login_event_ip (ip_address_hash, occurred_at),
    CONSTRAINT ck_security_login_principal
        CHECK (principal_type IN ('ADMINISTRATOR', 'USER')),
    CONSTRAINT ck_security_login_outcome
        CHECK (outcome IN ('SUCCESS', 'FAILURE', 'BLOCKED'))
) ENGINE=InnoDB COMMENT='统一登录安全事件';

CREATE TABLE security_risk_events (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外事件编号',
    event_type VARCHAR(48) NOT NULL COMMENT '验证码、设备、IP、支付或退款风险类型',
    risk_level VARCHAR(16) NOT NULL COMMENT '风险等级',
    subject_type VARCHAR(32) NOT NULL COMMENT '风险主体类型',
    subject_reference VARCHAR(128) NOT NULL COMMENT '脱敏主体或对外资源编号',
    business_code VARCHAR(64) NOT NULL COMMENT '触发事件的业务码',
    source_public_id CHAR(26) NULL COMMENT '关联业务记录编号',
    status VARCHAR(16) NOT NULL DEFAULT 'OPEN' COMMENT 'OPEN、RESOLVED、IGNORED',
    occurred_at DATETIME(3) NOT NULL COMMENT '事件发生时间',
    resolved_at DATETIME(3) NULL COMMENT '处理时间',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '写入时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_security_risk_event_public_id (public_id),
    KEY idx_security_risk_event_status_occurred (status, occurred_at, id),
    KEY idx_security_risk_event_type_occurred (event_type, occurred_at, id),
    CONSTRAINT ck_security_risk_level
        CHECK (risk_level IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    CONSTRAINT ck_security_risk_status
        CHECK (status IN ('OPEN', 'RESOLVED', 'IGNORED'))
) ENGINE=InnoDB COMMENT='统一安全风险事件';
