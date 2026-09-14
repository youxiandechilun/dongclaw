-- 建立由真实业务异常证据驱动的管理员异常工作队列。
USE dongclaw;

CREATE TABLE system_exceptions (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外异常编号',
    exception_type VARCHAR(64) NOT NULL COMMENT '异常类型',
    level VARCHAR(16) NOT NULL COMMENT 'LOW、MEDIUM、HIGH、CRITICAL',
    related_object_type VARCHAR(32) NOT NULL COMMENT '关联对象类型',
    related_object_public_id CHAR(26) NOT NULL COMMENT '关联对象对外编号',
    impact VARCHAR(255) NOT NULL COMMENT '可审计的影响摘要',
    suggested_action VARCHAR(255) NOT NULL COMMENT '建议处理动作',
    evidence_code VARCHAR(128) NOT NULL COMMENT '原始业务结果码或状态',
    fingerprint VARCHAR(160) NOT NULL COMMENT '异常来源去重指纹',
    status VARCHAR(16) NOT NULL DEFAULT 'OPEN' COMMENT '工作队列状态',
    occurred_at DATETIME(3) NOT NULL COMMENT '业务异常发生时间',
    handled_by BIGINT UNSIGNED NULL COMMENT '最近处理管理员',
    handling_reason VARCHAR(500) NULL COMMENT '最近处理原因',
    handled_at DATETIME(3) NULL COMMENT '最近处理时间',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '发现时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_system_exceptions_public_id (public_id),
    UNIQUE KEY uk_system_exceptions_fingerprint (fingerprint),
    KEY idx_system_exceptions_status_occurred (status, occurred_at, id),
    KEY idx_system_exceptions_type_occurred (exception_type, occurred_at, id),
    CONSTRAINT fk_system_exceptions_handler
        FOREIGN KEY (handled_by) REFERENCES administrators (id),
    CONSTRAINT ck_system_exceptions_level
        CHECK (level IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    CONSTRAINT ck_system_exceptions_status
        CHECK (status IN ('OPEN', 'PROCESSING', 'RESOLVED', 'IGNORED', 'WATCHING'))
) ENGINE=InnoDB COMMENT='管理员异常处理工作队列';

CREATE TABLE system_exception_actions (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外处理记录编号',
    exception_id BIGINT UNSIGNED NOT NULL COMMENT '关联异常',
    action_type VARCHAR(16) NOT NULL COMMENT 'RESOLVE、IGNORE、WATCH',
    previous_status VARCHAR(16) NOT NULL COMMENT '处理前状态',
    resulting_status VARCHAR(16) NOT NULL COMMENT '处理后状态',
    reason VARCHAR(500) NOT NULL COMMENT '处理原因',
    administrator_id BIGINT UNSIGNED NOT NULL COMMENT '处理管理员',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '处理时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_system_exception_actions_public_id (public_id),
    KEY idx_system_exception_actions_exception (exception_id, created_at, id),
    CONSTRAINT fk_system_exception_actions_exception
        FOREIGN KEY (exception_id) REFERENCES system_exceptions (id),
    CONSTRAINT fk_system_exception_actions_admin
        FOREIGN KEY (administrator_id) REFERENCES administrators (id),
    CONSTRAINT ck_system_exception_action_type
        CHECK (action_type IN ('RESOLVE', 'IGNORE', 'WATCH'))
) ENGINE=InnoDB COMMENT='异常处理记录';
