-- 建立消息供应商配置、模板校验、发送记录与验证码持久化结构。
USE dongclaw;

CREATE TABLE message_providers (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外供应商编号',
    provider_code VARCHAR(32) NOT NULL COMMENT '供应商代码',
    provider_name VARCHAR(64) NOT NULL COMMENT '供应商名称',
    channel_type VARCHAR(32) NOT NULL COMMENT '消息通道类型',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_message_providers_public_id (public_id),
    UNIQUE KEY uk_message_providers_code (provider_code)
) ENGINE=InnoDB COMMENT='消息供应商目录';

CREATE TABLE message_provider_configurations (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外配置编号',
    provider_id BIGINT UNSIGNED NOT NULL COMMENT '消息供应商内部主键',
    configuration_version BIGINT UNSIGNED NOT NULL COMMENT '供应商内配置版本',
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT' COMMENT '配置状态',
    access_key_id VARCHAR(128) NOT NULL COMMENT '供应商访问标识，不含 Secret',
    credential_public_id CHAR(26) NOT NULL COMMENT '不可回读安全凭据编号',
    sms_signature VARCHAR(70) NOT NULL COMMENT '短信签名',
    login_template_code VARCHAR(64) NOT NULL COMMENT '登录验证码模板编号',
    bind_phone_template_code VARCHAR(64) NOT NULL COMMENT '绑定手机号模板编号',
    security_alert_template_code VARCHAR(64) NOT NULL COMMENT '安全提醒模板编号',
    test_phone_number VARCHAR(32) NOT NULL COMMENT '登记的管理员测试手机号',
    test_phone_masked VARCHAR(32) NOT NULL COMMENT '测试手机号脱敏值',
    test_phone_hash CHAR(64) NOT NULL COMMENT '测试手机号摘要',
    verification_code_length TINYINT UNSIGNED NOT NULL COMMENT '验证码位数',
    verification_expires_seconds INT UNSIGNED NOT NULL COMMENT '验证码有效秒数',
    resend_after_seconds INT UNSIGNED NOT NULL COMMENT '同手机号重发间隔秒数',
    phone_hourly_limit INT UNSIGNED NOT NULL COMMENT '同手机号每小时发送上限',
    phone_daily_limit INT UNSIGNED NOT NULL COMMENT '同手机号每日发送上限',
    ip_hourly_limit INT UNSIGNED NOT NULL COMMENT '同 IP 每小时发送上限',
    ip_daily_limit INT UNSIGNED NOT NULL COMMENT '同 IP 每日发送上限',
    max_verification_failures INT UNSIGNED NOT NULL COMMENT '最大校验失败次数',
    verification_lock_seconds INT UNSIGNED NOT NULL COMMENT '校验锁定秒数',
    unit_cost_micros_yuan BIGINT UNSIGNED NOT NULL COMMENT '单条短信估算成本，单位为微元',
    last_validation_code VARCHAR(128) NULL COMMENT '最近真实校验结果码',
    last_validation_message VARCHAR(255) NULL COMMENT '最近真实校验安全摘要',
    last_validated_at DATETIME(3) NULL COMMENT '最近真实校验时间',
    published_at DATETIME(3) NULL COMMENT '发布时间',
    disabled_at DATETIME(3) NULL COMMENT '停用时间',
    created_by BIGINT UNSIGNED NOT NULL COMMENT '创建管理员内部主键',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_message_provider_configurations_public_id (public_id),
    UNIQUE KEY uk_message_provider_configurations_version (provider_id, configuration_version),
    KEY idx_message_provider_configurations_status (status, updated_at),
    KEY idx_message_provider_configurations_credential (credential_public_id),
    CONSTRAINT fk_message_provider_configurations_provider
        FOREIGN KEY (provider_id) REFERENCES message_providers (id),
    CONSTRAINT fk_message_provider_configurations_creator
        FOREIGN KEY (created_by) REFERENCES administrators (id)
) ENGINE=InnoDB COMMENT='消息供应商版本化配置';

CREATE TABLE message_templates (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外模板记录编号',
    configuration_id BIGINT UNSIGNED NOT NULL COMMENT '消息配置内部主键',
    template_purpose VARCHAR(32) NOT NULL COMMENT '模板用途',
    provider_template_code VARCHAR(64) NOT NULL COMMENT '供应商模板编号',
    sms_signature VARCHAR(70) NOT NULL COMMENT '短信签名快照',
    review_status VARCHAR(32) NOT NULL DEFAULT 'UNKNOWN' COMMENT '供应商审核状态',
    provider_status_code VARCHAR(128) NULL COMMENT '供应商审核状态码',
    validation_message VARCHAR(255) NULL COMMENT '真实校验安全摘要',
    last_validated_at DATETIME(3) NULL COMMENT '最近真实校验时间',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_message_templates_public_id (public_id),
    UNIQUE KEY uk_message_templates_configuration_purpose (configuration_id, template_purpose),
    KEY idx_message_templates_review_status (review_status, updated_at),
    CONSTRAINT fk_message_templates_configuration
        FOREIGN KEY (configuration_id) REFERENCES message_provider_configurations (id)
) ENGINE=InnoDB COMMENT='消息模板真实校验快照';

CREATE TABLE message_deliveries (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外发送记录编号',
    configuration_id BIGINT UNSIGNED NOT NULL COMMENT '消息配置内部主键',
    template_id BIGINT UNSIGNED NOT NULL COMMENT '消息模板内部主键',
    delivery_type VARCHAR(32) NOT NULL COMMENT '发送类型',
    message_purpose VARCHAR(32) NOT NULL COMMENT '消息用途',
    recipient_hash CHAR(64) NOT NULL COMMENT '接收方摘要',
    recipient_masked VARCHAR(64) NOT NULL COMMENT '接收方脱敏值',
    request_ip_hash CHAR(64) NOT NULL COMMENT '请求 IP 摘要',
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING' COMMENT '发送状态',
    provider_request_id VARCHAR(128) NULL COMMENT '供应商请求编号',
    provider_message_id VARCHAR(128) NULL COMMENT '供应商消息编号',
    provider_result_code VARCHAR(128) NULL COMMENT '供应商结果码',
    provider_result_message VARCHAR(255) NULL COMMENT '供应商结果安全摘要',
    estimated_cost_micros_yuan BIGINT UNSIGNED NOT NULL COMMENT '估算成本，单位为微元',
    request_id VARCHAR(128) NOT NULL COMMENT '请求追踪标识',
    sent_at DATETIME(3) NULL COMMENT '供应商受理时间',
    failed_at DATETIME(3) NULL COMMENT '发送失败时间',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_message_deliveries_public_id (public_id),
    KEY idx_message_deliveries_configuration_created (configuration_id, created_at),
    KEY idx_message_deliveries_recipient_created (recipient_hash, created_at),
    KEY idx_message_deliveries_ip_created (request_ip_hash, created_at),
    KEY idx_message_deliveries_status_created (status, created_at),
    CONSTRAINT fk_message_deliveries_configuration
        FOREIGN KEY (configuration_id) REFERENCES message_provider_configurations (id),
    CONSTRAINT fk_message_deliveries_template
        FOREIGN KEY (template_id) REFERENCES message_templates (id)
) ENGINE=InnoDB COMMENT='消息发送记录';

CREATE TABLE verification_codes (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外验证码记录编号',
    delivery_id BIGINT UNSIGNED NOT NULL COMMENT '消息发送记录内部主键',
    configuration_id BIGINT UNSIGNED NOT NULL COMMENT '消息配置内部主键',
    purpose VARCHAR(32) NOT NULL COMMENT '验证码用途',
    recipient_hash CHAR(64) NOT NULL COMMENT '手机号摘要',
    recipient_masked VARCHAR(32) NOT NULL COMMENT '手机号脱敏值',
    request_ip_hash CHAR(64) NOT NULL COMMENT '请求 IP 摘要',
    code_digest CHAR(64) NOT NULL COMMENT '带盐验证码摘要',
    code_salt VARCHAR(64) NOT NULL COMMENT '验证码随机盐',
    max_failed_attempts INT UNSIGNED NOT NULL COMMENT '校验失败上限快照',
    lock_seconds INT UNSIGNED NOT NULL COMMENT '锁定秒数快照',
    failed_attempts INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '累计校验失败次数',
    locked_until DATETIME(3) NULL COMMENT '校验锁定截止时间',
    expires_at DATETIME(3) NOT NULL COMMENT '验证码到期时间',
    consumed_at DATETIME(3) NULL COMMENT '验证码消费或失效时间',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_verification_codes_public_id (public_id),
    UNIQUE KEY uk_verification_codes_delivery (delivery_id),
    KEY idx_verification_codes_recipient_purpose (recipient_hash, purpose, created_at),
    KEY idx_verification_codes_expires (expires_at, consumed_at),
    CONSTRAINT fk_verification_codes_delivery
        FOREIGN KEY (delivery_id) REFERENCES message_deliveries (id),
    CONSTRAINT fk_verification_codes_configuration
        FOREIGN KEY (configuration_id) REFERENCES message_provider_configurations (id)
) ENGINE=InnoDB COMMENT='不可逆摘要验证码';
