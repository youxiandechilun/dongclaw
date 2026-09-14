-- 建立支付渠道配置、充值套餐、订单支付证据、回调、退款、发票和支付对账结构。
USE dongclaw;

CREATE TABLE payment_channels (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外渠道编号',
    channel_code VARCHAR(32) NOT NULL COMMENT '支付渠道代码',
    channel_name VARCHAR(64) NOT NULL COMMENT '支付渠道名称',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_payment_channels_public_id (public_id),
    UNIQUE KEY uk_payment_channels_code (channel_code)
) ENGINE=InnoDB COMMENT='支付渠道目录';

CREATE TABLE payment_channel_configurations (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外配置编号',
    channel_id BIGINT UNSIGNED NOT NULL COMMENT '支付渠道内部主键',
    configuration_version BIGINT UNSIGNED NOT NULL COMMENT '渠道内配置版本',
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT' COMMENT '配置状态',
    environment VARCHAR(16) NOT NULL COMMENT '供应商环境',
    app_id VARCHAR(128) NOT NULL COMMENT '供应商应用编号',
    merchant_id VARCHAR(128) NULL COMMENT '微信支付商户号',
    merchant_serial_number VARCHAR(128) NULL COMMENT '微信商户证书序列号',
    private_key_credential_public_id CHAR(26) NOT NULL COMMENT '商户或应用私钥凭据编号',
    api_secret_credential_public_id CHAR(26) NULL COMMENT '微信支付 API v3 密钥凭据编号',
    provider_public_key TEXT NOT NULL COMMENT '平台验签公钥或证书，不含私钥',
    notify_uri VARCHAR(1024) NOT NULL COMMENT '支付结果通知地址',
    create_order_enabled BOOLEAN NOT NULL COMMENT '是否允许创建订单',
    refund_enabled BOOLEAN NOT NULL COMMENT '是否允许退款',
    certificate_expires_at DATETIME(3) NULL COMMENT '平台证书到期时间',
    last_validation_code VARCHAR(128) NULL COMMENT '最近真实校验结果码',
    last_validation_message VARCHAR(255) NULL COMMENT '最近真实校验安全摘要',
    last_validated_at DATETIME(3) NULL COMMENT '最近真实校验时间',
    last_payment_at DATETIME(3) NULL COMMENT '最近支付成功时间',
    last_callback_at DATETIME(3) NULL COMMENT '最近合法回调时间',
    published_at DATETIME(3) NULL COMMENT '发布时间',
    disabled_at DATETIME(3) NULL COMMENT '停用时间',
    created_by BIGINT UNSIGNED NOT NULL COMMENT '创建管理员内部主键',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_payment_channel_configurations_public_id (public_id),
    UNIQUE KEY uk_payment_channel_configurations_version (channel_id, configuration_version),
    KEY idx_payment_channel_configurations_status (status, updated_at),
    KEY idx_payment_channel_configurations_private_key (private_key_credential_public_id),
    CONSTRAINT fk_payment_channel_configurations_channel
        FOREIGN KEY (channel_id) REFERENCES payment_channels (id),
    CONSTRAINT fk_payment_channel_configurations_creator
        FOREIGN KEY (created_by) REFERENCES administrators (id),
    CONSTRAINT fk_payment_channel_configurations_private_key
        FOREIGN KEY (private_key_credential_public_id) REFERENCES security_credentials (public_id),
    CONSTRAINT fk_payment_channel_configurations_api_secret
        FOREIGN KEY (api_secret_credential_public_id) REFERENCES security_credentials (public_id)
) ENGINE=InnoDB COMMENT='支付渠道版本化配置';

CREATE TABLE recharge_packages (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外套餐版本编号',
    package_key VARCHAR(64) NOT NULL COMMENT '套餐稳定业务键',
    package_version BIGINT UNSIGNED NOT NULL COMMENT '同套餐版本号',
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT' COMMENT '套餐状态',
    title VARCHAR(64) NOT NULL COMMENT '客户端套餐标题',
    price_fen BIGINT UNSIGNED NOT NULL COMMENT '支付金额，单位分',
    base_points BIGINT UNSIGNED NOT NULL COMMENT '基础积分',
    bonus_points BIGINT UNSIGNED NOT NULL COMMENT '赠送积分',
    recommended BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否推荐',
    purchase_limit_per_user INT UNSIGNED NULL COMMENT '每用户购买次数上限',
    effective_at DATETIME(3) NULL COMMENT '计划生效时间',
    expires_at DATETIME(3) NULL COMMENT '计划失效时间',
    published_at DATETIME(3) NULL COMMENT '发布时间',
    created_by BIGINT UNSIGNED NOT NULL COMMENT '创建管理员内部主键',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_recharge_packages_public_id (public_id),
    UNIQUE KEY uk_recharge_packages_key_version (package_key, package_version),
    KEY idx_recharge_packages_status_effective (status, effective_at, expires_at),
    CONSTRAINT fk_recharge_packages_creator
        FOREIGN KEY (created_by) REFERENCES administrators (id),
    CONSTRAINT ck_recharge_packages_price_positive CHECK (price_fen > 0),
    CONSTRAINT ck_recharge_packages_points_positive CHECK (base_points + bonus_points > 0)
) ENGINE=InnoDB COMMENT='版本化充值套餐';

ALTER TABLE recharge_orders
    ADD COLUMN order_number VARCHAR(64) NULL COMMENT '业务订单号' AFTER public_id,
    ADD COLUMN package_id BIGINT UNSIGNED NULL COMMENT '充值套餐版本内部主键' AFTER user_id,
    ADD COLUMN payment_configuration_id BIGINT UNSIGNED NULL COMMENT '支付配置内部主键' AFTER package_id,
    ADD COLUMN base_points BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '基础积分快照' AFTER amount_fen,
    ADD COLUMN bonus_points BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '赠送积分快照' AFTER base_points,
    ADD COLUMN idempotency_key_hash CHAR(64) NULL COMMENT '用户内创建幂等键摘要' AFTER payment_channel,
    ADD COLUMN payment_qr_content VARCHAR(2048) NULL COMMENT '供应商支付二维码内容' AFTER channel_order_id,
    ADD COLUMN payment_expires_at DATETIME(3) NULL COMMENT '支付意图到期时间' AFTER payment_qr_content,
    ADD COLUMN credited_at DATETIME(3) NULL COMMENT '积分到账时间' AFTER paid_at,
    ADD COLUMN closed_at DATETIME(3) NULL COMMENT '订单关闭时间' AFTER credited_at,
    ADD COLUMN failure_code VARCHAR(128) NULL COMMENT '失败安全结果码' AFTER closed_at,
    ADD COLUMN invoice_issued BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否已开票' AFTER failure_code,
    ADD COLUMN version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本' AFTER invoice_issued,
    ADD UNIQUE KEY uk_recharge_orders_order_number (order_number),
    ADD UNIQUE KEY uk_recharge_orders_user_idempotency (user_id, idempotency_key_hash),
    ADD KEY idx_recharge_orders_status_created (status, created_at),
    ADD CONSTRAINT fk_recharge_orders_package
        FOREIGN KEY (package_id) REFERENCES recharge_packages (id),
    ADD CONSTRAINT fk_recharge_orders_payment_configuration
        FOREIGN KEY (payment_configuration_id) REFERENCES payment_channel_configurations (id);

CREATE TABLE payment_callbacks (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外回调编号',
    channel_id BIGINT UNSIGNED NOT NULL COMMENT '支付渠道内部主键',
    configuration_id BIGINT UNSIGNED NOT NULL COMMENT '验签使用的配置内部主键',
    order_id BIGINT UNSIGNED NULL COMMENT '关联充值订单内部主键',
    provider_event_id VARCHAR(128) NOT NULL COMMENT '供应商事件或通知编号',
    provider_order_id VARCHAR(128) NULL COMMENT '供应商支付订单编号',
    merchant_order_number VARCHAR(64) NULL COMMENT '验签通过后解析的商户订单号，无效签名时为空',
    event_type VARCHAR(64) NOT NULL COMMENT '供应商事件类型',
    amount_fen BIGINT UNSIGNED NULL COMMENT '回调支付金额，单位分',
    paid_at DATETIME(3) NULL COMMENT '供应商支付完成时间',
    payload_sha256 CHAR(64) NOT NULL COMMENT '原始报文摘要',
    signature_valid BOOLEAN NOT NULL COMMENT '签名是否合法',
    processing_status VARCHAR(32) NOT NULL COMMENT '处理状态',
    processing_code VARCHAR(128) NULL COMMENT '处理结果码',
    processing_message VARCHAR(255) NULL COMMENT '处理结果安全摘要',
    processed_at DATETIME(3) NULL COMMENT '处理完成时间',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_payment_callbacks_public_id (public_id),
    UNIQUE KEY uk_payment_callbacks_channel_event (channel_id, provider_event_id),
    KEY idx_payment_callbacks_order_created (order_id, created_at),
    KEY idx_payment_callbacks_status_created (processing_status, created_at),
    CONSTRAINT fk_payment_callbacks_channel FOREIGN KEY (channel_id) REFERENCES payment_channels (id),
    CONSTRAINT fk_payment_callbacks_configuration
        FOREIGN KEY (configuration_id) REFERENCES payment_channel_configurations (id),
    CONSTRAINT fk_payment_callbacks_order FOREIGN KEY (order_id) REFERENCES recharge_orders (id)
) ENGINE=InnoDB COMMENT='支付回调验签与处理记录';

CREATE TABLE payment_refunds (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外退款编号',
    refund_number VARCHAR(64) NOT NULL COMMENT '商户退款单号',
    order_id BIGINT UNSIGNED NOT NULL COMMENT '充值订单内部主键',
    provider_refund_id VARCHAR(128) NULL COMMENT '供应商退款编号',
    amount_fen BIGINT UNSIGNED NOT NULL COMMENT '退款金额，单位分',
    points_recalled BIGINT UNSIGNED NOT NULL COMMENT '退款回收积分',
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING' COMMENT '退款状态',
    reason VARCHAR(255) NOT NULL COMMENT '退款原因',
    idempotency_key_hash CHAR(64) NOT NULL COMMENT '退款幂等键摘要',
    requested_by BIGINT UNSIGNED NOT NULL COMMENT '发起管理员内部主键',
    provider_result_code VARCHAR(128) NULL COMMENT '供应商结果码',
    requested_at DATETIME(3) NOT NULL COMMENT '发起时间',
    completed_at DATETIME(3) NULL COMMENT '退款完成时间',
    failed_at DATETIME(3) NULL COMMENT '退款失败时间',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_payment_refunds_public_id (public_id),
    UNIQUE KEY uk_payment_refunds_refund_number (refund_number),
    UNIQUE KEY uk_payment_refunds_idempotency (idempotency_key_hash),
    KEY idx_payment_refunds_order_created (order_id, created_at),
    KEY idx_payment_refunds_status_created (status, created_at),
    CONSTRAINT fk_payment_refunds_order FOREIGN KEY (order_id) REFERENCES recharge_orders (id),
    CONSTRAINT fk_payment_refunds_requester FOREIGN KEY (requested_by) REFERENCES administrators (id)
) ENGINE=InnoDB COMMENT='充值退款记录';

CREATE TABLE invoice_requests (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外开票申请编号',
    user_id BIGINT UNSIGNED NOT NULL COMMENT '申请用户内部主键',
    order_id BIGINT UNSIGNED NOT NULL COMMENT '充值订单内部主键',
    invoice_type VARCHAR(32) NOT NULL COMMENT '发票抬头类型',
    title VARCHAR(128) NOT NULL COMMENT '发票抬头',
    tax_number VARCHAR(64) NULL COMMENT '企业税号',
    recipient_email VARCHAR(254) NOT NULL COMMENT '接收邮箱',
    invoiceable_amount_fen BIGINT UNSIGNED NOT NULL COMMENT '可开票金额，单位分',
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING' COMMENT '申请状态',
    idempotency_key_hash CHAR(64) NOT NULL COMMENT '用户内申请幂等键摘要',
    accepted_by BIGINT UNSIGNED NULL COMMENT '受理管理员内部主键',
    accepted_at DATETIME(3) NULL COMMENT '受理时间',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '申请时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_invoice_requests_public_id (public_id),
    UNIQUE KEY uk_invoice_requests_order (order_id),
    UNIQUE KEY uk_invoice_requests_user_idempotency (user_id, idempotency_key_hash),
    KEY idx_invoice_requests_status_created (status, created_at),
    CONSTRAINT fk_invoice_requests_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_invoice_requests_order FOREIGN KEY (order_id) REFERENCES recharge_orders (id),
    CONSTRAINT fk_invoice_requests_acceptor FOREIGN KEY (accepted_by) REFERENCES administrators (id)
) ENGINE=InnoDB COMMENT='用户开票申请';

CREATE TABLE invoice_issue_records (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外开票记录编号',
    request_id BIGINT UNSIGNED NOT NULL COMMENT '开票申请内部主键',
    record_type VARCHAR(32) NOT NULL COMMENT '开票或红冲记录类型',
    invoice_number VARCHAR(128) NOT NULL COMMENT '真实发票或红字发票号码',
    file_resource_public_id CHAR(26) NULL COMMENT '发票文件资源编号',
    operator_id BIGINT UNSIGNED NOT NULL COMMENT '登记管理员内部主键',
    occurred_at DATETIME(3) NOT NULL COMMENT '开票或红冲发生时间',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '登记时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_invoice_issue_records_public_id (public_id),
    UNIQUE KEY uk_invoice_issue_records_number (invoice_number),
    KEY idx_invoice_issue_records_request_created (request_id, created_at),
    CONSTRAINT fk_invoice_issue_records_request FOREIGN KEY (request_id) REFERENCES invoice_requests (id),
    CONSTRAINT fk_invoice_issue_records_operator FOREIGN KEY (operator_id) REFERENCES administrators (id)
) ENGINE=InnoDB COMMENT='真实发票开具与红冲记录';

CREATE TABLE payment_reconciliations (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外对账编号',
    channel_id BIGINT UNSIGNED NOT NULL COMMENT '支付渠道内部主键',
    configuration_id BIGINT UNSIGNED NOT NULL COMMENT '真实查询使用的支付配置内部主键',
    reconciliation_date DATE NOT NULL COMMENT '对账业务日期',
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING' COMMENT '对账状态',
    provider_record_count BIGINT UNSIGNED NULL COMMENT '供应商记录数',
    local_record_count BIGINT UNSIGNED NULL COMMENT '本地记录数',
    mismatch_count BIGINT UNSIGNED NULL COMMENT '差异记录数',
    provider_total_fen BIGINT UNSIGNED NULL COMMENT '供应商合计金额，单位分',
    local_total_fen BIGINT UNSIGNED NULL COMMENT '本地合计金额，单位分',
    result_code VARCHAR(128) NULL COMMENT '对账结果码',
    result_message VARCHAR(255) NULL COMMENT '对账结果安全摘要',
    requested_by BIGINT UNSIGNED NOT NULL COMMENT '发起管理员内部主键',
    started_at DATETIME(3) NULL COMMENT '开始时间',
    completed_at DATETIME(3) NULL COMMENT '完成时间',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_payment_reconciliations_public_id (public_id),
    UNIQUE KEY uk_payment_reconciliations_channel_date (channel_id, reconciliation_date),
    KEY idx_payment_reconciliations_status_created (status, created_at),
    CONSTRAINT fk_payment_reconciliations_channel FOREIGN KEY (channel_id) REFERENCES payment_channels (id),
    CONSTRAINT fk_payment_reconciliations_configuration
        FOREIGN KEY (configuration_id) REFERENCES payment_channel_configurations (id),
    CONSTRAINT fk_payment_reconciliations_requester FOREIGN KEY (requested_by) REFERENCES administrators (id)
) ENGINE=InnoDB COMMENT='支付渠道日对账';
