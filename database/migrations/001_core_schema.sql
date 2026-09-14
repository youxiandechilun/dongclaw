CREATE DATABASE IF NOT EXISTS dongclaw
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

USE dongclaw;

CREATE TABLE users (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    public_id CHAR(26) NOT NULL,
    email VARCHAR(254) NULL,
    phone VARCHAR(32) NULL,
    password_hash VARCHAR(255) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_users_public_id (public_id),
    UNIQUE KEY uk_users_email (email),
    UNIQUE KEY uk_users_phone (phone)
) ENGINE=InnoDB;

CREATE TABLE usb_devices (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    public_id CHAR(26) NOT NULL,
    factory_code VARCHAR(64) NOT NULL,
    hardware_serial_hash CHAR(64) NOT NULL,
    product_batch VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING_ACTIVATION',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_usb_devices_public_id (public_id),
    UNIQUE KEY uk_usb_devices_factory_code (factory_code),
    KEY idx_usb_devices_serial_hash (hardware_serial_hash)
) ENGINE=InnoDB;

CREATE TABLE device_bindings (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    public_id CHAR(26) NOT NULL,
    user_id BIGINT UNSIGNED NOT NULL,
    device_id BIGINT UNSIGNED NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    bound_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    unbound_at DATETIME(3) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_device_bindings_public_id (public_id),
    KEY idx_device_bindings_user_status (user_id, status),
    KEY idx_device_bindings_device_status (device_id, status),
    CONSTRAINT fk_device_bindings_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_device_bindings_device FOREIGN KEY (device_id) REFERENCES usb_devices (id)
) ENGINE=InnoDB;

CREATE TABLE point_accounts (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    user_id BIGINT UNSIGNED NOT NULL,
    available_points BIGINT NOT NULL DEFAULT 0,
    frozen_points BIGINT NOT NULL DEFAULT 0,
    version BIGINT UNSIGNED NOT NULL DEFAULT 0,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_point_accounts_user (user_id),
    CONSTRAINT fk_point_accounts_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT ck_point_accounts_available CHECK (available_points >= -20),
    CONSTRAINT ck_point_accounts_frozen CHECK (frozen_points >= 0)
) ENGINE=InnoDB;

CREATE TABLE point_transactions (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    public_id CHAR(26) NOT NULL,
    account_id BIGINT UNSIGNED NOT NULL,
    transaction_type VARCHAR(32) NOT NULL,
    points_delta BIGINT NOT NULL,
    balance_after BIGINT NOT NULL,
    business_reference VARCHAR(64) NOT NULL,
    description VARCHAR(255) NOT NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_point_transactions_public_id (public_id),
    UNIQUE KEY uk_point_transactions_business_reference (business_reference),
    KEY idx_point_transactions_account_created (account_id, created_at),
    CONSTRAINT fk_point_transactions_account FOREIGN KEY (account_id) REFERENCES point_accounts (id)
) ENGINE=InnoDB;

CREATE TABLE recharge_orders (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    public_id CHAR(26) NOT NULL,
    user_id BIGINT UNSIGNED NOT NULL,
    amount_fen BIGINT UNSIGNED NOT NULL,
    points_amount BIGINT UNSIGNED NOT NULL,
    payment_channel VARCHAR(32) NOT NULL,
    channel_order_id VARCHAR(128) NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    paid_at DATETIME(3) NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_recharge_orders_public_id (public_id),
    UNIQUE KEY uk_recharge_orders_channel_order (payment_channel, channel_order_id),
    KEY idx_recharge_orders_user_created (user_id, created_at),
    CONSTRAINT fk_recharge_orders_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB;

CREATE TABLE ai_tasks (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    public_id CHAR(26) NOT NULL,
    user_id BIGINT UNSIGNED NOT NULL,
    device_id BIGINT UNSIGNED NOT NULL,
    assistant_code VARCHAR(32) NOT NULL,
    task_type VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'CREATED',
    reserved_points BIGINT UNSIGNED NOT NULL DEFAULT 0,
    settled_points BIGINT UNSIGNED NOT NULL DEFAULT 0,
    provider_task_id VARCHAR(128) NULL,
    result_downloaded BOOLEAN NOT NULL DEFAULT FALSE,
    result_expires_at DATETIME(3) NULL,
    error_code VARCHAR(64) NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    started_at DATETIME(3) NULL,
    completed_at DATETIME(3) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_ai_tasks_public_id (public_id),
    KEY idx_ai_tasks_user_created (user_id, created_at),
    KEY idx_ai_tasks_device_status (device_id, status),
    CONSTRAINT fk_ai_tasks_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_ai_tasks_device FOREIGN KEY (device_id) REFERENCES usb_devices (id)
) ENGINE=InnoDB;

CREATE TABLE client_releases (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    version VARCHAR(32) NOT NULL,
    channel VARCHAR(32) NOT NULL DEFAULT 'STABLE',
    minimum_version VARCHAR(32) NOT NULL,
    package_url VARCHAR(1024) NOT NULL,
    package_sha256 CHAR(64) NOT NULL,
    signature_text TEXT NOT NULL,
    mandatory BOOLEAN NOT NULL DEFAULT FALSE,
    published_at DATETIME(3) NOT NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_client_releases_version_channel (version, channel)
) ENGINE=InnoDB;
