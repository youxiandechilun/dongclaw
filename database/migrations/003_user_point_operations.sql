-- 补齐用户运营、U 盘重新绑定审批和人工积分调整所需结构。
USE dongclaw;

ALTER TABLE users
    ADD COLUMN last_active_at DATETIME(3) NULL COMMENT '最近活跃时间' AFTER status,
    ADD COLUMN status_reason VARCHAR(255) NULL COMMENT '最近一次状态变更原因' AFTER last_active_at,
    ADD COLUMN status_changed_by BIGINT UNSIGNED NULL COMMENT '最近一次状态变更管理员内部主键' AFTER status_reason,
    ADD COLUMN status_changed_at DATETIME(3) NULL COMMENT '最近一次状态变更时间' AFTER status_changed_by,
    ADD COLUMN version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本' AFTER status_changed_at,
    ADD KEY idx_users_status_created (status, created_at),
    ADD CONSTRAINT fk_users_status_changed_by
        FOREIGN KEY (status_changed_by) REFERENCES administrators (id);

ALTER TABLE device_bindings
    ADD COLUMN frozen_at DATETIME(3) NULL COMMENT '授权冻结时间' AFTER unbound_at,
    ADD COLUMN frozen_reason VARCHAR(255) NULL COMMENT '授权冻结原因' AFTER frozen_at,
    ADD COLUMN frozen_by BIGINT UNSIGNED NULL COMMENT '冻结授权的管理员内部主键' AFTER frozen_reason,
    ADD COLUMN version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本' AFTER frozen_by,
    ADD COLUMN updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间' AFTER version,
    ADD CONSTRAINT fk_device_bindings_frozen_by
        FOREIGN KEY (frozen_by) REFERENCES administrators (id);

ALTER TABLE point_transactions
    ADD COLUMN source VARCHAR(32) NOT NULL DEFAULT 'SYSTEM' COMMENT '流水来源' AFTER description,
    ADD COLUMN administrator_id BIGINT UNSIGNED NULL COMMENT '人工操作管理员内部主键' AFTER source,
    ADD COLUMN idempotency_key VARCHAR(128) NULL COMMENT '接口幂等键' AFTER administrator_id,
    ADD COLUMN request_fingerprint CHAR(64) NULL COMMENT '幂等请求摘要' AFTER idempotency_key,
    ADD COLUMN request_id VARCHAR(128) NULL COMMENT '请求追踪标识' AFTER request_fingerprint,
    ADD UNIQUE KEY uk_point_transactions_idempotency_key (idempotency_key),
    ADD KEY idx_point_transactions_created (created_at, id),
    ADD KEY idx_point_transactions_administrator (administrator_id, created_at),
    ADD CONSTRAINT fk_point_transactions_administrator
        FOREIGN KEY (administrator_id) REFERENCES administrators (id);

CREATE TABLE point_adjustment_requests (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外请求编号',
    idempotency_key VARCHAR(128) NOT NULL COMMENT '接口幂等键',
    user_id BIGINT UNSIGNED NOT NULL COMMENT '用户内部主键',
    request_fingerprint CHAR(64) NOT NULL COMMENT '规范化请求摘要',
    status VARCHAR(32) NOT NULL DEFAULT 'PROCESSING' COMMENT '处理状态',
    transaction_id BIGINT UNSIGNED NULL COMMENT '完成后关联积分流水内部主键',
    balance_before BIGINT NULL COMMENT '调整前余额',
    account_version_after BIGINT UNSIGNED NULL COMMENT '调整后账户版本',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_point_adjustment_requests_public_id (public_id),
    UNIQUE KEY uk_point_adjustment_requests_idempotency_key (idempotency_key),
    KEY idx_point_adjustment_requests_user_created (user_id, created_at),
    CONSTRAINT fk_point_adjustment_requests_user
        FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_point_adjustment_requests_transaction
        FOREIGN KEY (transaction_id) REFERENCES point_transactions (id)
) ENGINE=InnoDB COMMENT='人工积分调整幂等请求';

CREATE TABLE device_rebinding_approvals (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外审批编号',
    user_id BIGINT UNSIGNED NOT NULL COMMENT '用户内部主键',
    source_binding_id BIGINT UNSIGNED NOT NULL COMMENT '原授权绑定内部主键',
    administrator_id BIGINT UNSIGNED NOT NULL COMMENT '审批管理员内部主键',
    status VARCHAR(32) NOT NULL DEFAULT 'APPROVED' COMMENT '审批状态',
    reason VARCHAR(255) NOT NULL COMMENT '身份核对与审批原因',
    expires_at DATETIME(3) NOT NULL COMMENT '审批失效时间',
    consumed_at DATETIME(3) NULL COMMENT '新设备激活使用时间',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_device_rebinding_approvals_public_id (public_id),
    KEY idx_device_rebinding_approvals_user_status (user_id, status, expires_at),
    CONSTRAINT fk_device_rebinding_approvals_user
        FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_device_rebinding_approvals_binding
        FOREIGN KEY (source_binding_id) REFERENCES device_bindings (id),
    CONSTRAINT fk_device_rebinding_approvals_administrator
        FOREIGN KEY (administrator_id) REFERENCES administrators (id)
) ENGINE=InnoDB COMMENT='U 盘重新绑定审批';
