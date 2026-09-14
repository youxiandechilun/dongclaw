-- 补齐客户端 U 盘授权绑定、幂等证据、授权核验时间和绑定冲突记录。
USE dongclaw;

ALTER TABLE usb_devices
    ADD UNIQUE KEY uk_usb_devices_serial_hash (hardware_serial_hash);

ALTER TABLE device_bindings
    ADD COLUMN last_verified_at DATETIME(3) NULL
        COMMENT '客户端最近一次以真实设备指纹核验通过时间' AFTER frozen_reason,
    ADD COLUMN bind_idempotency_key_hash CHAR(64) NULL
        COMMENT '绑定请求幂等键摘要' AFTER last_verified_at,
    ADD COLUMN bind_request_fingerprint CHAR(64) NULL
        COMMENT '绑定请求规范化摘要' AFTER bind_idempotency_key_hash,
    ADD COLUMN unbind_idempotency_key_hash CHAR(64) NULL
        COMMENT '解绑请求幂等键摘要' AFTER bind_request_fingerprint,
    ADD COLUMN unbind_request_fingerprint CHAR(64) NULL
        COMMENT '解绑请求规范化摘要' AFTER unbind_idempotency_key_hash,
    ADD COLUMN active_user_id BIGINT UNSIGNED GENERATED ALWAYS AS (
        CASE WHEN status = 'ACTIVE' THEN user_id ELSE NULL END
    ) STORED COMMENT '用于限制每个用户仅有一个有效绑定',
    ADD COLUMN active_device_id BIGINT UNSIGNED GENERATED ALWAYS AS (
        CASE WHEN status = 'ACTIVE' THEN device_id ELSE NULL END
    ) STORED COMMENT '用于限制每个设备仅有一个有效绑定',
    ADD UNIQUE KEY uk_device_bindings_bind_idempotency (bind_idempotency_key_hash),
    ADD UNIQUE KEY uk_device_bindings_unbind_idempotency (unbind_idempotency_key_hash),
    ADD UNIQUE KEY uk_device_bindings_active_user (active_user_id),
    ADD UNIQUE KEY uk_device_bindings_active_device (active_device_id),
    ADD KEY idx_device_bindings_user_verified (user_id, last_verified_at);

CREATE TABLE device_binding_conflicts (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外冲突编号',
    user_id BIGINT UNSIGNED NOT NULL COMMENT '发起绑定的用户',
    candidate_device_id BIGINT UNSIGNED NOT NULL COMMENT '当前插入的候选设备',
    source_binding_id BIGINT UNSIGNED NOT NULL COMMENT '用户已有有效绑定',
    status VARCHAR(32) NOT NULL DEFAULT 'OPEN' COMMENT '冲突状态',
    resolved_at DATETIME(3) NULL COMMENT '冲突解决时间',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_device_binding_conflicts_public_id (public_id),
    KEY idx_device_binding_conflicts_user_status (user_id, status, created_at),
    CONSTRAINT fk_device_binding_conflicts_user
        FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_device_binding_conflicts_candidate
        FOREIGN KEY (candidate_device_id) REFERENCES usb_devices (id),
    CONSTRAINT fk_device_binding_conflicts_source
        FOREIGN KEY (source_binding_id) REFERENCES device_bindings (id),
    CONSTRAINT ck_device_binding_conflicts_status
        CHECK (status IN ('OPEN', 'RESOLVED'))
) ENGINE=InnoDB COMMENT='客户端 U 盘绑定冲突';
