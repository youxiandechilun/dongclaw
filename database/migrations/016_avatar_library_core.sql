CREATE TABLE avatar_groups (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外分组编号',
    label VARCHAR(64) NOT NULL COMMENT '分组名称',
    sort_order INT UNSIGNED NOT NULL COMMENT '分组排序',
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE' COMMENT '分组状态',
    created_by BIGINT UNSIGNED NOT NULL COMMENT '创建管理员内部主键',
    updated_by BIGINT UNSIGNED NOT NULL COMMENT '最后修改管理员内部主键',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_avatar_groups_public_id (public_id),
    UNIQUE KEY uk_avatar_groups_label (label),
    KEY idx_avatar_groups_status_order (status, sort_order, id),
    CONSTRAINT fk_avatar_groups_creator FOREIGN KEY (created_by) REFERENCES administrators (id),
    CONSTRAINT fk_avatar_groups_updater FOREIGN KEY (updated_by) REFERENCES administrators (id),
    CONSTRAINT ck_avatar_groups_status CHECK (status IN ('ACTIVE', 'DISABLED'))
) ENGINE=InnoDB COMMENT='客户端头像库分组';

CREATE TABLE avatar_resources (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外头像资源编号',
    owner_user_id BIGINT UNSIGNED NULL COMMENT '用户上传者内部主键',
    group_id BIGINT UNSIGNED NULL COMMENT '头像库分组内部主键',
    source VARCHAR(32) NOT NULL COMMENT '资源来源',
    label VARCHAR(100) NOT NULL COMMENT '资源标签',
    media_type VARCHAR(64) NOT NULL COMMENT '经内容识别的媒体类型',
    byte_size BIGINT UNSIGNED NOT NULL COMMENT '文件字节数',
    width INT UNSIGNED NOT NULL COMMENT '图片宽度',
    height INT UNSIGNED NOT NULL COMMENT '图片高度',
    content_sha256 CHAR(64) NOT NULL COMMENT '资源内容摘要',
    content MEDIUMBLOB NOT NULL COMMENT '头像二进制内容',
    status VARCHAR(32) NOT NULL COMMENT '资源状态',
    sort_order INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '组内排序',
    resource_version BIGINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '资源内容版本',
    uploaded_by_admin BIGINT UNSIGNED NULL COMMENT '管理员上传者内部主键',
    reviewed_by BIGINT UNSIGNED NULL COMMENT '审核管理员内部主键',
    review_reason VARCHAR(255) NULL COMMENT '审核意见',
    reviewed_at DATETIME(3) NULL COMMENT '审核时间',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_avatar_resources_public_id (public_id),
    KEY idx_avatar_resources_library (status, group_id, sort_order, id),
    KEY idx_avatar_resources_owner_created (owner_user_id, created_at),
    KEY idx_avatar_resources_digest (content_sha256),
    CONSTRAINT fk_avatar_resources_owner FOREIGN KEY (owner_user_id) REFERENCES users (id),
    CONSTRAINT fk_avatar_resources_group FOREIGN KEY (group_id) REFERENCES avatar_groups (id),
    CONSTRAINT fk_avatar_resources_uploader
        FOREIGN KEY (uploaded_by_admin) REFERENCES administrators (id),
    CONSTRAINT fk_avatar_resources_reviewer
        FOREIGN KEY (reviewed_by) REFERENCES administrators (id),
    CONSTRAINT ck_avatar_resources_source
        CHECK (source IN ('ADMIN_UPLOAD', 'USER_UPLOAD', 'AI_GENERATED')),
    CONSTRAINT ck_avatar_resources_status
        CHECK (status IN ('PENDING_REVIEW', 'ACTIVE', 'DISABLED', 'REJECTED', 'DELETED')),
    CONSTRAINT ck_avatar_resources_dimensions CHECK (width > 0 AND height > 0),
    CONSTRAINT ck_avatar_resources_owner CHECK (
        (source = 'ADMIN_UPLOAD' AND owner_user_id IS NULL AND uploaded_by_admin IS NOT NULL)
        OR (source IN ('USER_UPLOAD', 'AI_GENERATED') AND owner_user_id IS NOT NULL)
    )
) ENGINE=InnoDB COMMENT='头像二进制资源与发布状态';

CREATE TABLE avatar_upload_settings (
    singleton_key TINYINT UNSIGNED NOT NULL COMMENT '固定为一',
    max_file_size_bytes BIGINT UNSIGNED NOT NULL COMMENT '单文件最大字节数',
    min_width INT UNSIGNED NOT NULL COMMENT '最小宽度',
    max_width INT UNSIGNED NOT NULL COMMENT '最大宽度',
    min_height INT UNSIGNED NOT NULL COMMENT '最小高度',
    max_height INT UNSIGNED NOT NULL COMMENT '最大高度',
    max_user_uploads_per_day INT UNSIGNED NOT NULL COMMENT '每用户每日上传上限',
    default_resource_id BIGINT UNSIGNED NULL COMMENT '审核失效后的默认头像',
    updated_by BIGINT UNSIGNED NOT NULL COMMENT '最后修改管理员内部主键',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (singleton_key),
    CONSTRAINT fk_avatar_settings_default
        FOREIGN KEY (default_resource_id) REFERENCES avatar_resources (id),
    CONSTRAINT fk_avatar_settings_updater FOREIGN KEY (updated_by) REFERENCES administrators (id),
    CONSTRAINT ck_avatar_settings_singleton CHECK (singleton_key = 1),
    CONSTRAINT ck_avatar_settings_file_size
        CHECK (max_file_size_bytes BETWEEN 1024 AND 10485760),
    CONSTRAINT ck_avatar_settings_width CHECK (min_width > 0 AND max_width >= min_width),
    CONSTRAINT ck_avatar_settings_height CHECK (min_height > 0 AND max_height >= min_height),
    CONSTRAINT ck_avatar_settings_daily_limit
        CHECK (max_user_uploads_per_day BETWEEN 1 AND 100)
) ENGINE=InnoDB COMMENT='头像上传与审核限制';

CREATE TABLE avatar_allowed_media_types (
    setting_key TINYINT UNSIGNED NOT NULL COMMENT '头像设置固定主键',
    media_type VARCHAR(64) NOT NULL COMMENT '允许的媒体类型',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    PRIMARY KEY (setting_key, media_type),
    CONSTRAINT fk_avatar_allowed_types_setting
        FOREIGN KEY (setting_key) REFERENCES avatar_upload_settings (singleton_key)
        ON DELETE CASCADE,
    CONSTRAINT ck_avatar_allowed_types_media
        CHECK (media_type IN ('image/png', 'image/jpeg'))
) ENGINE=InnoDB COMMENT='头像允许上传媒体类型';

CREATE TABLE avatar_reviews (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外审核编号',
    resource_id BIGINT UNSIGNED NOT NULL COMMENT '头像资源内部主键',
    user_id BIGINT UNSIGNED NOT NULL COMMENT '上传用户内部主键',
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING' COMMENT '审核状态',
    decision_reason VARCHAR(255) NULL COMMENT '审核意见',
    reviewed_by BIGINT UNSIGNED NULL COMMENT '审核管理员内部主键',
    reviewed_at DATETIME(3) NULL COMMENT '审核时间',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_avatar_reviews_public_id (public_id),
    UNIQUE KEY uk_avatar_reviews_resource (resource_id),
    KEY idx_avatar_reviews_status_created (status, created_at, id),
    CONSTRAINT fk_avatar_reviews_resource FOREIGN KEY (resource_id) REFERENCES avatar_resources (id),
    CONSTRAINT fk_avatar_reviews_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_avatar_reviews_reviewer FOREIGN KEY (reviewed_by) REFERENCES administrators (id),
    CONSTRAINT ck_avatar_reviews_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED'))
) ENGINE=InnoDB COMMENT='用户上传头像审核队列';

CREATE TABLE avatar_library_revisions (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '头像库递增版本',
    resource_type VARCHAR(32) NOT NULL COMMENT '变更资源类型',
    resource_public_id CHAR(26) NOT NULL COMMENT '变更资源对外编号',
    changed_by BIGINT UNSIGNED NOT NULL COMMENT '变更管理员内部主键',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '变更时间',
    PRIMARY KEY (id),
    KEY idx_avatar_library_revisions_created (created_at, id),
    CONSTRAINT fk_avatar_library_revisions_admin
        FOREIGN KEY (changed_by) REFERENCES administrators (id),
    CONSTRAINT ck_avatar_library_revisions_type
        CHECK (resource_type IN ('GROUP', 'RESOURCE', 'SETTINGS', 'REVIEW'))
) ENGINE=InnoDB COMMENT='头像库客户端清单版本流水';
