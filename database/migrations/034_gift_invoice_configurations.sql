-- 建立赠送规则、赠送发放证据以及人工/电子开票配置版本。
USE dongclaw;

CREATE TABLE gift_rule_versions (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    public_id CHAR(26) NOT NULL,
    rule_key VARCHAR(64) NOT NULL,
    rule_version BIGINT UNSIGNED NOT NULL,
    rule_type VARCHAR(24) NOT NULL,
    name VARCHAR(128) NOT NULL,
    gift_points BIGINT UNSIGNED NOT NULL,
    starts_at DATETIME(3) NULL,
    ends_at DATETIME(3) NULL,
    per_user_limit INT UNSIGNED NOT NULL DEFAULT 1,
    status VARCHAR(24) NOT NULL DEFAULT 'DRAFT',
    published_at DATETIME(3) NULL,
    created_by BIGINT UNSIGNED NOT NULL,
    version BIGINT UNSIGNED NOT NULL DEFAULT 0,
    active_rule_key VARCHAR(64) GENERATED ALWAYS AS (
        IF(status = 'PUBLISHED', rule_key, NULL)) STORED,
    active_registration_type VARCHAR(24) GENERATED ALWAYS AS (
        IF(status = 'PUBLISHED' AND rule_type = 'REGISTRATION', rule_type, NULL)) STORED,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_gift_rules_public_id (public_id),
    UNIQUE KEY uk_gift_rules_key_version (rule_key, rule_version),
    UNIQUE KEY uk_gift_rules_active_key (active_rule_key),
    UNIQUE KEY uk_gift_rules_registration (active_registration_type),
    CONSTRAINT fk_gift_rules_creator FOREIGN KEY (created_by) REFERENCES administrators (id),
    CONSTRAINT ck_gift_rules_type CHECK (rule_type IN ('REGISTRATION', 'ACTIVITY')),
    CONSTRAINT ck_gift_rules_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'SUPERSEDED')),
    CONSTRAINT ck_gift_rules_points CHECK (gift_points > 0),
    CONSTRAINT ck_gift_rules_dates CHECK (ends_at IS NULL OR starts_at IS NULL OR ends_at > starts_at)
) ENGINE=InnoDB COMMENT='版本化积分赠送规则';

CREATE TABLE gift_grants (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    public_id CHAR(26) NOT NULL,
    rule_version_id BIGINT UNSIGNED NOT NULL,
    user_id BIGINT UNSIGNED NOT NULL,
    point_transaction_id BIGINT UNSIGNED NOT NULL,
    granted_points BIGINT UNSIGNED NOT NULL,
    granted_at DATETIME(3) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_gift_grants_public_id (public_id),
    UNIQUE KEY uk_gift_grants_rule_user (rule_version_id, user_id),
    CONSTRAINT fk_gift_grants_rule FOREIGN KEY (rule_version_id) REFERENCES gift_rule_versions (id),
    CONSTRAINT fk_gift_grants_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_gift_grants_transaction FOREIGN KEY (point_transaction_id) REFERENCES point_transactions (id)
) ENGINE=InnoDB COMMENT='积分赠送发放证据';

CREATE TABLE invoice_configuration_versions (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    public_id CHAR(26) NOT NULL,
    configuration_version BIGINT UNSIGNED NOT NULL,
    mode VARCHAR(16) NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'DRAFT',
    enterprise_name VARCHAR(128) NOT NULL,
    taxpayer_number VARCHAR(64) NOT NULL,
    contact_email VARCHAR(254) NOT NULL,
    provider_name VARCHAR(128) NULL,
    provider_api_uri VARCHAR(1024) NULL,
    credential_public_id CHAR(26) NULL,
    last_validation_code VARCHAR(128) NULL,
    last_validation_message VARCHAR(255) NULL,
    last_validated_at DATETIME(3) NULL,
    published_at DATETIME(3) NULL,
    created_by BIGINT UNSIGNED NOT NULL,
    version BIGINT UNSIGNED NOT NULL DEFAULT 0,
    active_singleton TINYINT GENERATED ALWAYS AS (IF(status = 'PUBLISHED', 1, NULL)) STORED,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_invoice_config_public_id (public_id),
    UNIQUE KEY uk_invoice_config_version (configuration_version),
    UNIQUE KEY uk_invoice_config_active (active_singleton),
    CONSTRAINT fk_invoice_config_creator FOREIGN KEY (created_by) REFERENCES administrators (id),
    CONSTRAINT fk_invoice_config_credential FOREIGN KEY (credential_public_id) REFERENCES security_credentials (public_id),
    CONSTRAINT ck_invoice_config_mode CHECK (mode IN ('MANUAL', 'ELECTRONIC')),
    CONSTRAINT ck_invoice_config_status CHECK (status IN ('DRAFT', 'READY', 'ERROR', 'PUBLISHED', 'SUPERSEDED'))
) ENGINE=InnoDB COMMENT='版本化开票流程配置';
