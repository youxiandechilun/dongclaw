-- 建立用户服务请求工作队列、幂等入口和不可覆盖的处理记录。
USE dongclaw;

CREATE TABLE user_service_requests (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外请求编号',
    user_id BIGINT UNSIGNED NOT NULL COMMENT '所属用户',
    request_type VARCHAR(40) NOT NULL COMMENT '请求类型',
    source VARCHAR(24) NOT NULL COMMENT '请求来源',
    priority VARCHAR(16) NOT NULL DEFAULT 'NORMAL' COMMENT '优先级',
    status VARCHAR(24) NOT NULL DEFAULT 'SUBMITTED' COMMENT '处理状态',
    subject VARCHAR(200) NOT NULL COMMENT '请求主题',
    description TEXT NOT NULL COMMENT '用户提交的请求说明',
    related_object_type VARCHAR(40) NULL COMMENT '关联业务类型',
    related_object_public_id CHAR(26) NULL COMMENT '关联业务对外编号',
    deadline_at DATETIME(3) NOT NULL COMMENT '处理期限',
    submitted_at DATETIME(3) NOT NULL COMMENT '提交时间',
    accepted_by BIGINT UNSIGNED NULL COMMENT '受理管理员',
    accepted_at DATETIME(3) NULL COMMENT '受理时间',
    last_processed_at DATETIME(3) NULL COMMENT '最近处理时间',
    resolved_by BIGINT UNSIGNED NULL COMMENT '完结管理员',
    resolved_at DATETIME(3) NULL COMMENT '完结时间',
    resolution_summary VARCHAR(2000) NULL COMMENT '完结说明',
    idempotency_key_hash CHAR(64) NOT NULL COMMENT '用户内幂等键摘要',
    request_fingerprint CHAR(64) NOT NULL COMMENT '请求参数摘要',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    active_cancellation_user_id BIGINT UNSIGNED GENERATED ALWAYS AS (
        CASE WHEN request_type = 'ACCOUNT_CANCELLATION'
                  AND status IN ('SUBMITTED', 'ACCEPTED', 'PROCESSING')
             THEN user_id ELSE NULL END
    ) STORED COMMENT '用户有效注销申请唯一键',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_service_requests_public_id (public_id),
    UNIQUE KEY uk_user_service_requests_idempotency (user_id, idempotency_key_hash),
    UNIQUE KEY uk_user_service_requests_active_cancellation (active_cancellation_user_id),
    KEY idx_user_service_requests_status_deadline (status, deadline_at),
    KEY idx_user_service_requests_user_created (user_id, created_at),
    CONSTRAINT fk_user_service_requests_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_user_service_requests_acceptor
        FOREIGN KEY (accepted_by) REFERENCES administrators (id),
    CONSTRAINT fk_user_service_requests_resolver
        FOREIGN KEY (resolved_by) REFERENCES administrators (id),
    CONSTRAINT ck_user_service_requests_type CHECK (request_type IN (
        'LOGIN_APPEAL', 'FREEZE_APPEAL', 'ACCOUNT_CANCELLATION',
        'PERSONAL_DATA_ACCESS', 'PERSONAL_DATA_CORRECTION', 'PERSONAL_DATA_DELETION',
        'PAYMENT_DISPUTE', 'REFUND_DISPUTE', 'POINT_DISPUTE', 'INVOICE_ISSUE',
        'DEVICE_REBINDING', 'OTHER'
    )),
    CONSTRAINT ck_user_service_requests_source CHECK (
        source IN ('CLIENT', 'ADMIN', 'SYSTEM', 'CUSTOMER_SERVICE')
    ),
    CONSTRAINT ck_user_service_requests_priority CHECK (
        priority IN ('LOW', 'NORMAL', 'HIGH', 'URGENT')
    ),
    CONSTRAINT ck_user_service_requests_status CHECK (
        status IN ('SUBMITTED', 'ACCEPTED', 'PROCESSING', 'RESOLVED', 'REJECTED', 'CANCELLED')
    )
) ENGINE=InnoDB COMMENT='用户账户与服务请求工作队列';

CREATE TABLE user_service_request_records (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外处理记录编号',
    request_id BIGINT UNSIGNED NOT NULL COMMENT '所属用户请求',
    administrator_id BIGINT UNSIGNED NOT NULL COMMENT '处理管理员',
    record_type VARCHAR(24) NOT NULL COMMENT '记录类型',
    content VARCHAR(2000) NOT NULL COMMENT '真实处理内容',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '记录时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_service_request_records_public_id (public_id),
    KEY idx_user_service_request_records_request_created (request_id, created_at, id),
    CONSTRAINT fk_user_service_request_records_request
        FOREIGN KEY (request_id) REFERENCES user_service_requests (id),
    CONSTRAINT fk_user_service_request_records_administrator
        FOREIGN KEY (administrator_id) REFERENCES administrators (id),
    CONSTRAINT ck_user_service_request_records_type CHECK (
        record_type IN ('ACCEPTED', 'PROCESSING_NOTE', 'RESOLVED', 'REJECTED')
    )
) ENGINE=InnoDB COMMENT='不可覆盖的用户请求处理记录';
