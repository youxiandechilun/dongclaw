-- 按天核对积分结算、AI 任务与上游成本，结果由后端固化，前端只展示核对结论。
USE dongclaw;

CREATE TABLE point_cost_audits (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外核对批次编号',
    audit_date DATE NOT NULL COMMENT 'Asia/Shanghai 业务日期',
    status VARCHAR(32) NOT NULL COMMENT '核对状态',
    point_transaction_count BIGINT UNSIGNED NULL COMMENT '积分流水数量',
    task_count BIGINT UNSIGNED NULL COMMENT 'AI 任务数量',
    usage_record_count BIGINT UNSIGNED NULL COMMENT '上游用量记录数量',
    mismatch_count BIGINT UNSIGNED NULL COMMENT '差异数量',
    mismatch_points BIGINT UNSIGNED NULL COMMENT '差异涉及积分总量',
    mismatch_cost_minor BIGINT UNSIGNED NULL COMMENT '差异涉及上游成本最小单位总量',
    requested_by BIGINT UNSIGNED NOT NULL COMMENT '发起管理员内部主键',
    started_at DATETIME(3) NOT NULL COMMENT '开始时间',
    completed_at DATETIME(3) NULL COMMENT '完成时间',
    failure_message VARCHAR(255) NULL COMMENT '失败安全摘要',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    running_date DATE GENERATED ALWAYS AS (
        CASE WHEN status = 'RUNNING' THEN audit_date ELSE NULL END
    ) STORED COMMENT '同日运行任务唯一键',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_point_cost_audits_public_id (public_id),
    UNIQUE KEY uk_point_cost_audits_running_date (running_date),
    KEY idx_point_cost_audits_date_created (audit_date, created_at),
    CONSTRAINT fk_point_cost_audits_requester
        FOREIGN KEY (requested_by) REFERENCES administrators (id),
    CONSTRAINT ck_point_cost_audits_status CHECK (
        status IN ('RUNNING', 'COMPLETED', 'COMPLETED_WITH_MISMATCH', 'FAILED')
    )
) ENGINE=InnoDB COMMENT='积分与上游成本核对批次';

CREATE TABLE point_cost_audit_items (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外差异编号',
    audit_id BIGINT UNSIGNED NOT NULL COMMENT '核对批次内部主键',
    mismatch_type VARCHAR(64) NOT NULL COMMENT '七类差异类型',
    task_id BIGINT UNSIGNED NULL COMMENT '关联 AI 任务内部主键',
    task_public_id CHAR(26) NULL COMMENT '任务编号快照',
    point_transaction_public_id CHAR(26) NULL COMMENT '积分流水编号快照',
    usage_record_public_id CHAR(26) NULL COMMENT '上游用量编号快照',
    provider_charge_id VARCHAR(128) NULL COMMENT '上游扣费编号',
    point_amount BIGINT UNSIGNED NULL COMMENT '差异积分量',
    upstream_cost_minor BIGINT UNSIGNED NULL COMMENT '上游成本最小单位',
    currency CHAR(3) NULL COMMENT '上游成本币种',
    status VARCHAR(16) NOT NULL DEFAULT 'OPEN' COMMENT '处理状态',
    resolution_reason VARCHAR(500) NULL COMMENT '处理原因',
    resolved_by BIGINT UNSIGNED NULL COMMENT '处理管理员内部主键',
    resolved_at DATETIME(3) NULL COMMENT '处理时间',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_point_cost_audit_items_public_id (public_id),
    UNIQUE KEY uk_point_cost_audit_items_type_task (audit_id, mismatch_type, task_id),
    KEY idx_point_cost_audit_items_status_type (audit_id, status, mismatch_type),
    CONSTRAINT fk_point_cost_audit_items_audit
        FOREIGN KEY (audit_id) REFERENCES point_cost_audits (id),
    CONSTRAINT fk_point_cost_audit_items_task
        FOREIGN KEY (task_id) REFERENCES ai_tasks (id),
    CONSTRAINT fk_point_cost_audit_items_resolver
        FOREIGN KEY (resolved_by) REFERENCES administrators (id),
    CONSTRAINT ck_point_cost_audit_items_status CHECK (
        status IN ('OPEN', 'RESOLVED', 'IGNORED')
    )
) ENGINE=InnoDB COMMENT='积分与上游成本核对差异明细';
