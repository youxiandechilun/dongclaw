-- 建立官方 dong虾 客户端配置清单快照与可回滚版本。
USE dongclaw;

CREATE TABLE official_assistant_manifests (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外清单编号',
    manifest_version BIGINT UNSIGNED NOT NULL COMMENT '单调递增清单版本',
    status VARCHAR(32) NOT NULL COMMENT '清单状态',
    operation_type VARCHAR(32) NOT NULL COMMENT '发布或回滚操作',
    rollback_source_manifest_id BIGINT UNSIGNED NULL COMMENT '回滚来源清单内部主键',
    idempotency_key_hash CHAR(64) NOT NULL COMMENT '操作幂等键摘要',
    request_fingerprint CHAR(64) NOT NULL COMMENT '操作请求指纹',
    published_by BIGINT UNSIGNED NOT NULL COMMENT '发布管理员内部主键',
    published_at DATETIME(3) NOT NULL COMMENT '发布时间',
    active_marker TINYINT GENERATED ALWAYS AS (
        CASE WHEN status = 'ACTIVE' THEN 1 ELSE NULL END
    ) STORED COMMENT '生效清单唯一键',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_official_assistant_manifests_public_id (public_id),
    UNIQUE KEY uk_official_assistant_manifests_version (manifest_version),
    UNIQUE KEY uk_official_assistant_manifests_active (active_marker),
    UNIQUE KEY uk_official_assistant_manifests_idempotency (idempotency_key_hash),
    CONSTRAINT fk_official_assistant_manifests_source
        FOREIGN KEY (rollback_source_manifest_id) REFERENCES official_assistant_manifests (id),
    CONSTRAINT fk_official_assistant_manifests_publisher
        FOREIGN KEY (published_by) REFERENCES administrators (id)
) ENGINE=InnoDB COMMENT='官方 dong虾 客户端清单版本';

CREATE TABLE official_assistant_manifest_items (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    manifest_id BIGINT UNSIGNED NOT NULL COMMENT '清单内部主键',
    assistant_version_id BIGINT UNSIGNED NOT NULL COMMENT '助手配置版本内部主键',
    sort_order INT UNSIGNED NOT NULL COMMENT '该版清单内排序',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_official_assistant_manifest_items_assistant
        (manifest_id, assistant_version_id),
    KEY idx_official_assistant_manifest_items_order (manifest_id, sort_order, id),
    CONSTRAINT fk_official_assistant_manifest_items_manifest
        FOREIGN KEY (manifest_id) REFERENCES official_assistant_manifests (id),
    CONSTRAINT fk_official_assistant_manifest_items_version
        FOREIGN KEY (assistant_version_id) REFERENCES official_assistant_versions (id)
) ENGINE=InnoDB COMMENT='官方 dong虾 客户端清单条目';
