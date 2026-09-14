-- 建立 Skill 分类、版本化签名包、结构化能力元数据和自定义助手安装记录。
USE dongclaw;

CREATE TABLE skill_categories (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外分类编号',
    category_key VARCHAR(64) NOT NULL COMMENT '稳定分类键',
    label VARCHAR(64) NOT NULL COMMENT '分类名称',
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE' COMMENT '分类状态',
    sort_order INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '排序',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_by BIGINT UNSIGNED NOT NULL COMMENT '创建管理员',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_skill_categories_public_id (public_id),
    UNIQUE KEY uk_skill_categories_key (category_key),
    KEY idx_skill_categories_status_sort (status, sort_order),
    CONSTRAINT fk_skill_categories_creator
        FOREIGN KEY (created_by) REFERENCES administrators (id),
    CONSTRAINT ck_skill_categories_status CHECK (status IN ('ACTIVE', 'DISABLED'))
) ENGINE=InnoDB COMMENT='Skill 分类';

CREATE TABLE skills (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外 Skill 编号',
    skill_key VARCHAR(64) NOT NULL COMMENT '稳定 Skill 键',
    category_id BIGINT UNSIGNED NOT NULL COMMENT '分类内部主键',
    name VARCHAR(100) NOT NULL COMMENT '名称',
    summary VARCHAR(255) NOT NULL COMMENT '摘要',
    description TEXT NOT NULL COMMENT '完整说明',
    icon_url VARCHAR(1024) NULL COMMENT '图标地址',
    publisher VARCHAR(100) NOT NULL COMMENT '发布者',
    publisher_verified BOOLEAN NOT NULL DEFAULT FALSE COMMENT '发布者是否认证',
    permission_level VARCHAR(32) NOT NULL COMMENT '权限等级',
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT' COMMENT 'Skill 状态',
    current_version_id BIGINT UNSIGNED NULL COMMENT '当前发布版本',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_by BIGINT UNSIGNED NOT NULL COMMENT '创建管理员',
    paused_at DATETIME(3) NULL COMMENT '暂停时间',
    removed_at DATETIME(3) NULL COMMENT '下架时间',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_skills_public_id (public_id),
    UNIQUE KEY uk_skills_key (skill_key),
    KEY idx_skills_category_status (category_id, status, updated_at),
    CONSTRAINT fk_skills_category FOREIGN KEY (category_id) REFERENCES skill_categories (id),
    CONSTRAINT fk_skills_creator FOREIGN KEY (created_by) REFERENCES administrators (id),
    CONSTRAINT ck_skills_permission CHECK (
        permission_level IN ('LOW', 'MEDIUM', 'HIGH')
    ),
    CONSTRAINT ck_skills_status CHECK (
        status IN ('DRAFT', 'REVIEWING', 'READY_TO_PUBLISH',
                   'PUBLISHED', 'PAUSED', 'REMOVED')
    )
) ENGINE=InnoDB COMMENT='Skill 元数据';

CREATE TABLE skill_versions (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外版本编号',
    skill_id BIGINT UNSIGNED NOT NULL COMMENT 'Skill 内部主键',
    semantic_version VARCHAR(32) NOT NULL COMMENT '语义版本',
    status VARCHAR(32) NOT NULL DEFAULT 'READY_TO_PUBLISH' COMMENT '版本状态',
    minimum_client_version VARCHAR(32) NOT NULL COMMENT '最低客户端版本',
    package_media_type VARCHAR(128) NOT NULL COMMENT '包媒体类型',
    package_size_bytes BIGINT UNSIGNED NOT NULL COMMENT '包字节数',
    package_sha256 CHAR(64) NOT NULL COMMENT '包 SHA-256',
    package_content MEDIUMBLOB NOT NULL COMMENT '签名 Skill 包内容',
    signature_algorithm VARCHAR(32) NOT NULL COMMENT '签名算法',
    signing_public_key VARCHAR(256) NOT NULL COMMENT 'X.509 公钥 Base64',
    signing_key_fingerprint CHAR(64) NOT NULL COMMENT '公钥 SHA-256 指纹',
    signature_value VARCHAR(256) NOT NULL COMMENT '签名 Base64',
    signature_verified BOOLEAN NOT NULL DEFAULT FALSE COMMENT '签名是否验证通过',
    security_note VARCHAR(500) NULL COMMENT '安全说明',
    accesses_network BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否访问网络',
    executes_local_code BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否执行本地代码',
    uses_high_cost_model BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否调用高成本模型',
    requires_points BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否消耗积分',
    minimum_estimated_points BIGINT UNSIGNED NULL COMMENT '预估积分下限',
    maximum_estimated_points BIGINT UNSIGNED NULL COMMENT '预估积分上限',
    changelog_note VARCHAR(1000) NOT NULL COMMENT '更新说明',
    released_at DATETIME(3) NULL COMMENT '发布时间',
    revoked_at DATETIME(3) NULL COMMENT '撤销时间',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_by BIGINT UNSIGNED NOT NULL COMMENT '创建管理员',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_skill_versions_public_id (public_id),
    UNIQUE KEY uk_skill_versions_number (skill_id, semantic_version),
    KEY idx_skill_versions_status_time (skill_id, status, released_at),
    CONSTRAINT fk_skill_versions_skill FOREIGN KEY (skill_id) REFERENCES skills (id),
    CONSTRAINT fk_skill_versions_creator FOREIGN KEY (created_by) REFERENCES administrators (id),
    CONSTRAINT ck_skill_versions_status CHECK (
        status IN ('READY_TO_PUBLISH', 'PUBLISHED', 'REVOKED')
    ),
    CONSTRAINT ck_skill_versions_signature CHECK (signature_algorithm = 'Ed25519'),
    CONSTRAINT ck_skill_versions_points CHECK (
        (requires_points = FALSE
            AND minimum_estimated_points IS NULL
            AND maximum_estimated_points IS NULL)
        OR (requires_points = TRUE
            AND minimum_estimated_points IS NOT NULL
            AND maximum_estimated_points IS NOT NULL
            AND minimum_estimated_points <= maximum_estimated_points)
    )
) ENGINE=InnoDB COMMENT='Skill 签名包版本';

ALTER TABLE skills
    ADD CONSTRAINT fk_skills_current_version
        FOREIGN KEY (current_version_id) REFERENCES skill_versions (id);

CREATE TABLE skill_version_items (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    skill_version_id BIGINT UNSIGNED NOT NULL COMMENT 'Skill 版本内部主键',
    item_type VARCHAR(32) NOT NULL COMMENT '结构化条目类型',
    item_value VARCHAR(255) NOT NULL COMMENT '条目内容',
    sort_order INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '排序',
    PRIMARY KEY (id),
    UNIQUE KEY uk_skill_version_items_order (skill_version_id, item_type, sort_order),
    CONSTRAINT fk_skill_version_items_version
        FOREIGN KEY (skill_version_id) REFERENCES skill_versions (id),
    CONSTRAINT ck_skill_version_items_type CHECK (
        item_type IN ('TAG', 'SCENARIO', 'REQUIRED_TOOL',
                      'SUPPORTED_INPUT', 'SUPPORTED_OUTPUT')
    )
) ENGINE=InnoDB COMMENT='Skill 版本结构化条目';

CREATE TABLE skill_version_examples (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    skill_version_id BIGINT UNSIGNED NOT NULL COMMENT 'Skill 版本内部主键',
    title VARCHAR(100) NOT NULL COMMENT '示例标题',
    body VARCHAR(1000) NOT NULL COMMENT '示例内容',
    sort_order INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '排序',
    PRIMARY KEY (id),
    UNIQUE KEY uk_skill_version_examples_order (skill_version_id, sort_order),
    CONSTRAINT fk_skill_version_examples_version
        FOREIGN KEY (skill_version_id) REFERENCES skill_versions (id)
) ENGINE=InnoDB COMMENT='Skill 版本示例';

CREATE TABLE skill_version_permissions (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    skill_version_id BIGINT UNSIGNED NOT NULL COMMENT 'Skill 版本内部主键',
    permission_key VARCHAR(64) NOT NULL COMMENT '权限键',
    label VARCHAR(100) NOT NULL COMMENT '权限名称',
    explanation VARCHAR(500) NOT NULL COMMENT '权限说明',
    sort_order INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '排序',
    PRIMARY KEY (id),
    UNIQUE KEY uk_skill_version_permissions_key (skill_version_id, permission_key),
    CONSTRAINT fk_skill_version_permissions_version
        FOREIGN KEY (skill_version_id) REFERENCES skill_versions (id)
) ENGINE=InnoDB COMMENT='Skill 版本权限';

CREATE TABLE skill_version_relations (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    skill_version_id BIGINT UNSIGNED NOT NULL COMMENT 'Skill 版本内部主键',
    relation_type VARCHAR(32) NOT NULL COMMENT '依赖或冲突',
    related_skill_id BIGINT UNSIGNED NOT NULL COMMENT '关联 Skill 内部主键',
    PRIMARY KEY (id),
    UNIQUE KEY uk_skill_version_relations (skill_version_id, relation_type, related_skill_id),
    CONSTRAINT fk_skill_version_relations_version
        FOREIGN KEY (skill_version_id) REFERENCES skill_versions (id),
    CONSTRAINT fk_skill_version_relations_skill
        FOREIGN KEY (related_skill_id) REFERENCES skills (id),
    CONSTRAINT ck_skill_version_relations_type CHECK (
        relation_type IN ('DEPENDENCY', 'CONFLICT')
    )
) ENGINE=InnoDB COMMENT='Skill 版本依赖与冲突';

CREATE TABLE skill_installations (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外安装编号',
    user_id BIGINT UNSIGNED NOT NULL COMMENT '用户内部主键',
    custom_assistant_id BIGINT UNSIGNED NOT NULL COMMENT '目标自定义助手',
    skill_id BIGINT UNSIGNED NOT NULL COMMENT 'Skill 内部主键',
    skill_version_id BIGINT UNSIGNED NOT NULL COMMENT '安装版本内部主键',
    status VARCHAR(32) NOT NULL DEFAULT 'RUNNING' COMMENT '安装状态',
    enabled BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否启用',
    installed_package_sha256 CHAR(64) NULL COMMENT '客户端实际写入包摘要',
    idempotency_key_hash CHAR(64) NOT NULL COMMENT '用户内幂等摘要',
    request_fingerprint CHAR(64) NOT NULL COMMENT '请求指纹',
    failure_reason VARCHAR(255) NULL COMMENT '安全失败摘要',
    completed_at DATETIME(3) NULL COMMENT '完成时间',
    uninstalled_at DATETIME(3) NULL COMMENT '卸载时间',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    active_installation TINYINT GENERATED ALWAYS AS (
        CASE WHEN status IN ('RUNNING', 'ACTIVE', 'DISABLED') THEN 1 ELSE NULL END
    ) STORED COMMENT '单助手单 Skill 活动安装唯一键',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_skill_installations_public_id (public_id),
    UNIQUE KEY uk_skill_installations_idempotency (user_id, idempotency_key_hash),
    UNIQUE KEY uk_skill_installations_active (
        custom_assistant_id, skill_id, active_installation
    ),
    KEY idx_skill_installations_user_status (user_id, status, updated_at),
    CONSTRAINT fk_skill_installations_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_skill_installations_assistant
        FOREIGN KEY (custom_assistant_id) REFERENCES custom_assistants (id),
    CONSTRAINT fk_skill_installations_skill FOREIGN KEY (skill_id) REFERENCES skills (id),
    CONSTRAINT fk_skill_installations_version
        FOREIGN KEY (skill_version_id) REFERENCES skill_versions (id),
    CONSTRAINT ck_skill_installations_status CHECK (
        status IN ('RUNNING', 'ACTIVE', 'DISABLED', 'FAILED', 'CANCELLED', 'UNINSTALLED')
    )
) ENGINE=InnoDB COMMENT='自定义助手 Skill 安装记录';

CREATE TABLE skill_installation_steps (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    installation_id BIGINT UNSIGNED NOT NULL COMMENT '安装记录内部主键',
    step_order INT UNSIGNED NOT NULL COMMENT '步骤顺序',
    step_code VARCHAR(32) NOT NULL COMMENT '安装步骤',
    status VARCHAR(32) NOT NULL COMMENT '步骤状态',
    progress_percent INT UNSIGNED NULL COMMENT '进度百分比',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_skill_installation_steps_order (installation_id, step_order),
    CONSTRAINT fk_skill_installation_steps_installation
        FOREIGN KEY (installation_id) REFERENCES skill_installations (id),
    CONSTRAINT ck_skill_installation_steps_code CHECK (
        step_code IN ('DOWNLOAD', 'VERIFY_SIGNATURE', 'WRITE_DEVICE', 'UPDATE_CAPABILITY')
    ),
    CONSTRAINT ck_skill_installation_steps_status CHECK (
        status IN ('PENDING', 'RUNNING', 'SUCCEEDED', 'FAILED')
    ),
    CONSTRAINT ck_skill_installation_steps_progress CHECK (
        progress_percent IS NULL OR progress_percent <= 100
    )
) ENGINE=InnoDB COMMENT='Skill 客户端安装步骤';
