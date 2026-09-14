-- 建立 AI 服务连接、模型目录、场景路由、积分规则、用量记录和任务运营结构。
USE dongclaw;

CREATE TABLE ai_service_connections (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外连接编号',
    connection_key VARCHAR(64) NOT NULL COMMENT '连接稳定业务键',
    display_name VARCHAR(128) NOT NULL COMMENT '管理员显示名称',
    created_by BIGINT UNSIGNED NOT NULL COMMENT '创建管理员内部主键',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_ai_service_connections_public_id (public_id),
    UNIQUE KEY uk_ai_service_connections_key (connection_key),
    CONSTRAINT fk_ai_service_connections_creator
        FOREIGN KEY (created_by) REFERENCES administrators (id)
) ENGINE=InnoDB COMMENT='AI 服务逻辑连接';

CREATE TABLE ai_service_connection_versions (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外连接配置版本编号',
    connection_id BIGINT UNSIGNED NOT NULL COMMENT '逻辑连接内部主键',
    configuration_version BIGINT UNSIGNED NOT NULL COMMENT '连接配置版本',
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT' COMMENT '配置状态',
    protocol VARCHAR(32) NOT NULL COMMENT '供应商兼容协议',
    base_uri VARCHAR(1024) NOT NULL COMMENT '供应商 API 基础地址',
    api_key_credential_public_id CHAR(26) NOT NULL COMMENT 'API Key 安全凭据编号',
    validation_model_identifier VARCHAR(128) NOT NULL COMMENT '真实校验使用的供应商模型标识',
    request_timeout_ms INT UNSIGNED NOT NULL COMMENT '单次请求超时毫秒',
    maximum_concurrency INT UNSIGNED NOT NULL COMMENT '最大并发请求数',
    warning_balance_minor BIGINT UNSIGNED NULL COMMENT '余额告警阈值，货币最小单位',
    currency CHAR(3) NULL COMMENT '余额与成本币种',
    last_validation_code VARCHAR(128) NULL COMMENT '最近真实校验结果码',
    last_validation_message VARCHAR(255) NULL COMMENT '最近真实校验安全摘要',
    last_validated_at DATETIME(3) NULL COMMENT '最近真实校验时间',
    published_at DATETIME(3) NULL COMMENT '发布时间',
    disabled_at DATETIME(3) NULL COMMENT '停用时间',
    created_by BIGINT UNSIGNED NOT NULL COMMENT '创建管理员内部主键',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    active_connection_id BIGINT UNSIGNED GENERATED ALWAYS AS (
        CASE WHEN status = 'ACTIVE' THEN connection_id ELSE NULL END
    ) STORED COMMENT '生效版本唯一键',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_ai_service_connection_versions_public_id (public_id),
    UNIQUE KEY uk_ai_service_connection_versions_number (connection_id, configuration_version),
    UNIQUE KEY uk_ai_service_connection_versions_active (active_connection_id),
    KEY idx_ai_service_connection_versions_status (status, updated_at),
    CONSTRAINT fk_ai_service_connection_versions_connection
        FOREIGN KEY (connection_id) REFERENCES ai_service_connections (id),
    CONSTRAINT fk_ai_service_connection_versions_credential
        FOREIGN KEY (api_key_credential_public_id) REFERENCES security_credentials (public_id),
    CONSTRAINT fk_ai_service_connection_versions_creator
        FOREIGN KEY (created_by) REFERENCES administrators (id),
    CONSTRAINT ck_ai_service_connection_versions_timeout
        CHECK (request_timeout_ms BETWEEN 1000 AND 120000),
    CONSTRAINT ck_ai_service_connection_versions_concurrency
        CHECK (maximum_concurrency BETWEEN 1 AND 1000)
) ENGINE=InnoDB COMMENT='AI 服务版本化连接配置';

CREATE TABLE ai_models (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外模型版本编号',
    model_key VARCHAR(64) NOT NULL COMMENT '模型稳定业务键',
    model_version BIGINT UNSIGNED NOT NULL COMMENT '模型配置版本',
    connection_version_id BIGINT UNSIGNED NOT NULL COMMENT '所属连接配置版本内部主键',
    display_name VARCHAR(128) NOT NULL COMMENT '管理员显示名称',
    provider_model_identifier VARCHAR(128) NOT NULL COMMENT '供应商模型标识',
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT' COMMENT '模型状态',
    text_generation BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否支持文本生成',
    image_understanding BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否支持图片理解',
    image_generation BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否支持图片生成',
    video_generation BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否支持视频生成',
    tool_calling BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否支持工具调用',
    maximum_input_units BIGINT UNSIGNED NULL COMMENT '最大输入计量单位',
    maximum_output_units BIGINT UNSIGNED NULL COMMENT '最大输出计量单位',
    last_validation_code VARCHAR(128) NULL COMMENT '最近能力校验结果码',
    last_validation_message VARCHAR(255) NULL COMMENT '最近能力校验安全摘要',
    last_validated_at DATETIME(3) NULL COMMENT '最近能力校验时间',
    enabled_at DATETIME(3) NULL COMMENT '启用时间',
    disabled_at DATETIME(3) NULL COMMENT '停用时间',
    created_by BIGINT UNSIGNED NOT NULL COMMENT '创建管理员内部主键',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    active_model_key VARCHAR(64) GENERATED ALWAYS AS (
        CASE WHEN status = 'ACTIVE' THEN model_key ELSE NULL END
    ) STORED COMMENT '生效模型唯一键',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_ai_models_public_id (public_id),
    UNIQUE KEY uk_ai_models_key_version (model_key, model_version),
    UNIQUE KEY uk_ai_models_active_key (active_model_key),
    KEY idx_ai_models_connection_status (connection_version_id, status),
    CONSTRAINT fk_ai_models_connection_version
        FOREIGN KEY (connection_version_id) REFERENCES ai_service_connection_versions (id),
    CONSTRAINT fk_ai_models_creator FOREIGN KEY (created_by) REFERENCES administrators (id),
    CONSTRAINT ck_ai_models_capability CHECK (
        text_generation OR image_understanding OR image_generation OR video_generation
    )
) ENGINE=InnoDB COMMENT='AI 模型版本目录';

CREATE TABLE ai_model_price_versions (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外价格版本编号',
    model_id BIGINT UNSIGNED NOT NULL COMMENT '模型版本内部主键',
    price_version BIGINT UNSIGNED NOT NULL COMMENT '价格版本',
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT' COMMENT '价格状态',
    currency CHAR(3) NOT NULL COMMENT '成本币种',
    input_cost_per_million_minor BIGINT UNSIGNED NULL COMMENT '每百万输入单位成本',
    output_cost_per_million_minor BIGINT UNSIGNED NULL COMMENT '每百万输出单位成本',
    image_cost_minor BIGINT UNSIGNED NULL COMMENT '每张图片成本',
    video_second_cost_minor BIGINT UNSIGNED NULL COMMENT '每秒视频成本',
    effective_at DATETIME(3) NULL COMMENT '生效时间',
    published_at DATETIME(3) NULL COMMENT '发布时间',
    created_by BIGINT UNSIGNED NOT NULL COMMENT '创建管理员内部主键',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    active_model_id BIGINT UNSIGNED GENERATED ALWAYS AS (
        CASE WHEN status = 'ACTIVE' THEN model_id ELSE NULL END
    ) STORED COMMENT '生效价格唯一键',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_ai_model_prices_public_id (public_id),
    UNIQUE KEY uk_ai_model_prices_version (model_id, price_version),
    UNIQUE KEY uk_ai_model_prices_active (active_model_id),
    CONSTRAINT fk_ai_model_prices_model FOREIGN KEY (model_id) REFERENCES ai_models (id),
    CONSTRAINT fk_ai_model_prices_creator FOREIGN KEY (created_by) REFERENCES administrators (id)
) ENGINE=InnoDB COMMENT='AI 模型上游成本价格版本';

CREATE TABLE ai_scene_routes (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外场景路由版本编号',
    scene_code VARCHAR(64) NOT NULL COMMENT '任务场景代码',
    route_version BIGINT UNSIGNED NOT NULL COMMENT '场景路由版本',
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT' COMMENT '路由状态',
    primary_model_id BIGINT UNSIGNED NOT NULL COMMENT '主模型版本内部主键',
    fallback_model_id BIGINT UNSIGNED NULL COMMENT '备用模型版本内部主键',
    maximum_retries INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '最大重试次数',
    task_timeout_seconds INT UNSIGNED NOT NULL COMMENT '任务超时秒数',
    published_at DATETIME(3) NULL COMMENT '发布时间',
    created_by BIGINT UNSIGNED NOT NULL COMMENT '创建管理员内部主键',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    active_scene_code VARCHAR(64) GENERATED ALWAYS AS (
        CASE WHEN status = 'ACTIVE' THEN scene_code ELSE NULL END
    ) STORED COMMENT '生效场景路由唯一键',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_ai_scene_routes_public_id (public_id),
    UNIQUE KEY uk_ai_scene_routes_version (scene_code, route_version),
    UNIQUE KEY uk_ai_scene_routes_active (active_scene_code),
    KEY idx_ai_scene_routes_models (primary_model_id, fallback_model_id),
    CONSTRAINT fk_ai_scene_routes_primary_model FOREIGN KEY (primary_model_id) REFERENCES ai_models (id),
    CONSTRAINT fk_ai_scene_routes_fallback_model FOREIGN KEY (fallback_model_id) REFERENCES ai_models (id),
    CONSTRAINT fk_ai_scene_routes_creator FOREIGN KEY (created_by) REFERENCES administrators (id),
    CONSTRAINT ck_ai_scene_routes_retry CHECK (maximum_retries <= 10),
    CONSTRAINT ck_ai_scene_routes_timeout CHECK (task_timeout_seconds BETWEEN 1 AND 86400),
    CONSTRAINT ck_ai_scene_routes_models CHECK (
        fallback_model_id IS NULL OR fallback_model_id <> primary_model_id
    )
) ENGINE=InnoDB COMMENT='版本化 AI 场景路由';

CREATE TABLE point_billing_rules (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外积分规则版本编号',
    rule_key VARCHAR(64) NOT NULL COMMENT '积分规则稳定业务键',
    scene_code VARCHAR(64) NOT NULL COMMENT '适用任务场景代码',
    rule_version BIGINT UNSIGNED NOT NULL COMMENT '积分规则版本',
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT' COMMENT '规则状态',
    reserved_points BIGINT UNSIGNED NOT NULL COMMENT '任务创建预留积分',
    base_points BIGINT UNSIGNED NOT NULL COMMENT '成功任务基础积分',
    input_units_per_point BIGINT UNSIGNED NULL COMMENT '每积分可用输入单位',
    output_units_per_point BIGINT UNSIGNED NULL COMMENT '每积分可用输出单位',
    image_points BIGINT UNSIGNED NULL COMMENT '每张生成图片积分',
    video_second_points BIGINT UNSIGNED NULL COMMENT '每秒生成视频积分',
    maximum_settled_points BIGINT UNSIGNED NOT NULL COMMENT '单任务最大结算积分',
    failure_charge_points BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '失败任务保留积分',
    published_at DATETIME(3) NULL COMMENT '发布时间',
    created_by BIGINT UNSIGNED NOT NULL COMMENT '创建管理员内部主键',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    active_rule_key VARCHAR(64) GENERATED ALWAYS AS (
        CASE WHEN status = 'ACTIVE' THEN rule_key ELSE NULL END
    ) STORED COMMENT '生效积分规则唯一键',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_point_billing_rules_public_id (public_id),
    UNIQUE KEY uk_point_billing_rules_key_version (rule_key, rule_version),
    UNIQUE KEY uk_point_billing_rules_active (active_rule_key),
    KEY idx_point_billing_rules_scene_status (scene_code, status),
    CONSTRAINT fk_point_billing_rules_creator FOREIGN KEY (created_by) REFERENCES administrators (id),
    CONSTRAINT ck_point_billing_rules_maximum
        CHECK (reserved_points <= maximum_settled_points),
    CONSTRAINT ck_point_billing_rules_failure
        CHECK (failure_charge_points <= reserved_points)
) ENGINE=InnoDB COMMENT='版本化任务积分规则';

ALTER TABLE ai_tasks
    ADD COLUMN assistant_type VARCHAR(32) NULL COMMENT '官方或自定义 dong虾 类型' AFTER assistant_code,
    ADD COLUMN assistant_public_id CHAR(26) NULL COMMENT '助手对外编号快照' AFTER assistant_type,
    ADD COLUMN input_type VARCHAR(32) NULL COMMENT '任务输入类型' AFTER task_type,
    ADD COLUMN connection_version_id BIGINT UNSIGNED NULL COMMENT '连接配置版本内部主键' AFTER input_type,
    ADD COLUMN model_id BIGINT UNSIGNED NULL COMMENT '模型版本内部主键' AFTER connection_version_id,
    ADD COLUMN scene_route_id BIGINT UNSIGNED NULL COMMENT '场景路由版本内部主键' AFTER model_id,
    ADD COLUMN billing_rule_id BIGINT UNSIGNED NULL COMMENT '积分规则版本内部主键' AFTER scene_route_id,
    ADD COLUMN retry_of_task_id BIGINT UNSIGNED NULL COMMENT '原任务内部主键' AFTER billing_rule_id,
    ADD COLUMN attempt_number INT UNSIGNED NOT NULL DEFAULT 1 COMMENT '任务尝试序号' AFTER retry_of_task_id,
    ADD COLUMN refunded_points BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '已返还积分' AFTER settled_points,
    ADD COLUMN client_version VARCHAR(64) NULL COMMENT '客户端版本快照' AFTER provider_task_id,
    ADD COLUMN idempotency_key_hash CHAR(64) NULL COMMENT '用户内任务幂等摘要' AFTER client_version,
    ADD COLUMN request_id VARCHAR(128) NULL COMMENT '创建请求追踪标识' AFTER idempotency_key_hash,
    ADD COLUMN error_message VARCHAR(255) NULL COMMENT '安全错误摘要' AFTER error_code,
    ADD COLUMN version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本' AFTER error_message,
    ADD COLUMN updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间' AFTER created_at,
    ADD UNIQUE KEY uk_ai_tasks_user_idempotency (user_id, idempotency_key_hash),
    ADD KEY idx_ai_tasks_status_created (status, created_at),
    ADD KEY idx_ai_tasks_model_created (model_id, created_at),
    ADD CONSTRAINT fk_ai_tasks_connection_version
        FOREIGN KEY (connection_version_id) REFERENCES ai_service_connection_versions (id),
    ADD CONSTRAINT fk_ai_tasks_model FOREIGN KEY (model_id) REFERENCES ai_models (id),
    ADD CONSTRAINT fk_ai_tasks_scene_route FOREIGN KEY (scene_route_id) REFERENCES ai_scene_routes (id),
    ADD CONSTRAINT fk_ai_tasks_billing_rule FOREIGN KEY (billing_rule_id) REFERENCES point_billing_rules (id),
    ADD CONSTRAINT fk_ai_tasks_retry_of FOREIGN KEY (retry_of_task_id) REFERENCES ai_tasks (id),
    ADD CONSTRAINT ck_ai_tasks_refund CHECK (refunded_points <= settled_points);

CREATE TABLE ai_task_stages (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外阶段编号',
    task_id BIGINT UNSIGNED NOT NULL COMMENT 'AI 任务内部主键',
    stage_number INT UNSIGNED NOT NULL COMMENT '任务内阶段序号',
    stage_code VARCHAR(64) NOT NULL COMMENT '阶段代码',
    status VARCHAR(32) NOT NULL COMMENT '阶段状态',
    provider_request_id VARCHAR(128) NULL COMMENT '上游请求编号',
    error_code VARCHAR(128) NULL COMMENT '安全错误码',
    started_at DATETIME(3) NULL COMMENT '开始时间',
    completed_at DATETIME(3) NULL COMMENT '完成时间',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_ai_task_stages_public_id (public_id),
    UNIQUE KEY uk_ai_task_stages_number (task_id, stage_number),
    KEY idx_ai_task_stages_status_created (status, created_at),
    CONSTRAINT fk_ai_task_stages_task FOREIGN KEY (task_id) REFERENCES ai_tasks (id)
) ENGINE=InnoDB COMMENT='AI 任务阶段记录';

CREATE TABLE ai_usage_records (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外用量记录编号',
    task_id BIGINT UNSIGNED NOT NULL COMMENT 'AI 任务内部主键',
    stage_id BIGINT UNSIGNED NULL COMMENT '任务阶段内部主键',
    connection_version_id BIGINT UNSIGNED NOT NULL COMMENT '连接配置版本内部主键',
    model_id BIGINT UNSIGNED NOT NULL COMMENT '模型版本内部主键',
    price_version_id BIGINT UNSIGNED NULL COMMENT '估算使用的价格版本内部主键',
    provider_request_id VARCHAR(128) NULL COMMENT '上游请求编号',
    provider_charge_id VARCHAR(128) NULL COMMENT '上游扣费编号',
    input_units BIGINT UNSIGNED NULL COMMENT '可核验输入计量单位',
    output_units BIGINT UNSIGNED NULL COMMENT '可核验输出计量单位',
    image_count INT UNSIGNED NULL COMMENT '生成图片数量',
    video_seconds BIGINT UNSIGNED NULL COMMENT '生成视频秒数',
    cost_basis VARCHAR(32) NOT NULL COMMENT '实际、估算或未知成本依据',
    cost_minor BIGINT UNSIGNED NULL COMMENT '上游成本，货币最小单位',
    currency CHAR(3) NULL COMMENT '成本币种',
    latency_ms BIGINT UNSIGNED NULL COMMENT '上游请求耗时毫秒',
    succeeded BOOLEAN NOT NULL COMMENT '上游调用是否成功',
    result_code VARCHAR(128) NOT NULL COMMENT '上游安全结果码',
    occurred_at DATETIME(3) NOT NULL COMMENT '用量发生时间',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '记录时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_ai_usage_records_public_id (public_id),
    UNIQUE KEY uk_ai_usage_records_provider_request (connection_version_id, provider_request_id),
    KEY idx_ai_usage_records_task_created (task_id, created_at),
    KEY idx_ai_usage_records_model_occurred (model_id, occurred_at),
    CONSTRAINT fk_ai_usage_records_task FOREIGN KEY (task_id) REFERENCES ai_tasks (id),
    CONSTRAINT fk_ai_usage_records_stage FOREIGN KEY (stage_id) REFERENCES ai_task_stages (id),
    CONSTRAINT fk_ai_usage_records_connection
        FOREIGN KEY (connection_version_id) REFERENCES ai_service_connection_versions (id),
    CONSTRAINT fk_ai_usage_records_model FOREIGN KEY (model_id) REFERENCES ai_models (id),
    CONSTRAINT fk_ai_usage_records_price FOREIGN KEY (price_version_id) REFERENCES ai_model_price_versions (id),
    CONSTRAINT ck_ai_usage_records_cost CHECK (
        (cost_basis = 'UNKNOWN' AND cost_minor IS NULL)
        OR (cost_basis IN ('ACTUAL', 'ESTIMATED') AND cost_minor IS NOT NULL AND currency IS NOT NULL)
    )
) ENGINE=InnoDB COMMENT='AI 上游用量与成本记录';

CREATE TABLE ai_connection_snapshots (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外快照编号',
    connection_version_id BIGINT UNSIGNED NOT NULL COMMENT '连接配置版本内部主键',
    status VARCHAR(32) NOT NULL COMMENT '连接健康状态',
    balance_minor BIGINT UNSIGNED NULL COMMENT '供应商账户余额最小单位',
    currency CHAR(3) NULL COMMENT '余额币种',
    average_latency_ms BIGINT UNSIGNED NULL COMMENT '平均请求耗时毫秒',
    error_rate_basis_points INT UNSIGNED NULL COMMENT '错误率万分比',
    provider_result_code VARCHAR(128) NOT NULL COMMENT '供应商安全结果码',
    synchronized_at DATETIME(3) NOT NULL COMMENT '同步时间',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_ai_connection_snapshots_public_id (public_id),
    KEY idx_ai_connection_snapshots_connection_time (connection_version_id, synchronized_at),
    CONSTRAINT fk_ai_connection_snapshots_connection
        FOREIGN KEY (connection_version_id) REFERENCES ai_service_connection_versions (id),
    CONSTRAINT ck_ai_connection_snapshots_error_rate
        CHECK (error_rate_basis_points IS NULL OR error_rate_basis_points <= 10000)
) ENGINE=InnoDB COMMENT='AI 服务连接余额与健康快照';

CREATE TABLE ai_task_point_refunds (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外任务积分返还编号',
    task_id BIGINT UNSIGNED NOT NULL COMMENT 'AI 任务内部主键',
    points BIGINT UNSIGNED NOT NULL COMMENT '返还积分',
    reason VARCHAR(255) NOT NULL COMMENT '返还原因',
    idempotency_key_hash CHAR(64) NOT NULL COMMENT '返还幂等摘要',
    requested_by BIGINT UNSIGNED NOT NULL COMMENT '操作管理员内部主键',
    point_transaction_id BIGINT UNSIGNED NOT NULL COMMENT '积分流水内部主键',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_ai_task_point_refunds_public_id (public_id),
    UNIQUE KEY uk_ai_task_point_refunds_idempotency (idempotency_key_hash),
    KEY idx_ai_task_point_refunds_task_created (task_id, created_at),
    CONSTRAINT fk_ai_task_point_refunds_task FOREIGN KEY (task_id) REFERENCES ai_tasks (id),
    CONSTRAINT fk_ai_task_point_refunds_requester FOREIGN KEY (requested_by) REFERENCES administrators (id),
    CONSTRAINT fk_ai_task_point_refunds_transaction
        FOREIGN KEY (point_transaction_id) REFERENCES point_transactions (id),
    CONSTRAINT ck_ai_task_point_refunds_points CHECK (points > 0)
) ENGINE=InnoDB COMMENT='管理员 AI 任务积分返还记录';
