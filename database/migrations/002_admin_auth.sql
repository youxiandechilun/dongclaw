-- 建立管理员账号、角色、会话和操作日志，为管理员认证与审计提供持久化结构。
-- 影响表：admin_roles、administrators、administrator_role_assignments、admin_sessions、admin_operation_logs。

USE dongclaw;

CREATE TABLE admin_roles (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部自增主键',
    public_id CHAR(26) NOT NULL COMMENT '对外角色编号 ULID',
    role_code VARCHAR(64) NOT NULL COMMENT '角色代码',
    role_name VARCHAR(64) NOT NULL COMMENT '角色名称',
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE' COMMENT '角色状态：ACTIVE、DISABLED',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_admin_roles_public_id (public_id),
    UNIQUE KEY uk_admin_roles_role_code (role_code)
) ENGINE=InnoDB COMMENT='管理员角色';

CREATE TABLE administrators (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部自增主键',
    public_id CHAR(26) NOT NULL COMMENT '对外管理员编号 ULID',
    username VARCHAR(64) NOT NULL COMMENT '管理员登录名',
    password_hash VARCHAR(255) NOT NULL COMMENT 'BCrypt 口令摘要',
    display_name VARCHAR(64) NOT NULL COMMENT '管理员显示名称',
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE' COMMENT '账号状态：ACTIVE、DISABLED',
    failed_login_count BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '连续登录失败次数',
    locked_until DATETIME(3) NULL COMMENT '登录锁定截止时间',
    last_login_at DATETIME(3) NULL COMMENT '最近登录成功时间',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_administrators_public_id (public_id),
    UNIQUE KEY uk_administrators_username (username),
    KEY idx_administrators_status (status)
) ENGINE=InnoDB COMMENT='管理员账号';

CREATE TABLE administrator_role_assignments (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部自增主键',
    public_id CHAR(26) NOT NULL COMMENT '对外分配记录编号 ULID',
    administrator_id BIGINT UNSIGNED NOT NULL COMMENT '管理员内部主键',
    role_id BIGINT UNSIGNED NOT NULL COMMENT '角色内部主键',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_admin_role_assignments_public_id (public_id),
    UNIQUE KEY uk_admin_role_assignments_pair (administrator_id, role_id),
    KEY idx_admin_role_assignments_role (role_id),
    CONSTRAINT fk_admin_role_assignments_administrator
        FOREIGN KEY (administrator_id) REFERENCES administrators (id),
    CONSTRAINT fk_admin_role_assignments_role
        FOREIGN KEY (role_id) REFERENCES admin_roles (id)
) ENGINE=InnoDB COMMENT='管理员与角色分配关系';

CREATE TABLE admin_sessions (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部自增主键',
    public_id CHAR(26) NOT NULL COMMENT '对外会话编号 ULID',
    administrator_id BIGINT UNSIGNED NOT NULL COMMENT '管理员内部主键',
    access_token_hash CHAR(64) NOT NULL COMMENT 'Access Token 的 SHA-256 摘要',
    refresh_token_hash CHAR(64) NOT NULL COMMENT 'Refresh Token 的 SHA-256 摘要',
    csrf_token_hash CHAR(64) NOT NULL COMMENT 'CSRF Token 的 SHA-256 摘要',
    access_expires_at DATETIME(3) NOT NULL COMMENT 'Access Token 到期时间',
    refresh_expires_at DATETIME(3) NOT NULL COMMENT 'Refresh Token 到期时间',
    revoked_at DATETIME(3) NULL COMMENT '会话撤销时间',
    last_used_at DATETIME(3) NOT NULL COMMENT '最近使用时间',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_admin_sessions_public_id (public_id),
    UNIQUE KEY uk_admin_sessions_access_hash (access_token_hash),
    UNIQUE KEY uk_admin_sessions_refresh_hash (refresh_token_hash),
    KEY idx_admin_sessions_administrator_revoked (administrator_id, revoked_at),
    KEY idx_admin_sessions_refresh_expires (refresh_expires_at),
    CONSTRAINT fk_admin_sessions_administrator
        FOREIGN KEY (administrator_id) REFERENCES administrators (id)
) ENGINE=InnoDB COMMENT='管理员登录会话';

CREATE TABLE admin_operation_logs (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部自增主键',
    public_id CHAR(26) NOT NULL COMMENT '对外日志编号 ULID',
    administrator_id BIGINT UNSIGNED NULL COMMENT '管理员内部主键，未知登录名失败时为空',
    event_type VARCHAR(64) NOT NULL COMMENT '事件类型',
    resource_type VARCHAR(64) NOT NULL COMMENT '关联资源类型',
    resource_public_id CHAR(26) NULL COMMENT '关联资源对外编号',
    business_code VARCHAR(64) NOT NULL COMMENT '业务结果码',
    request_id VARCHAR(128) NOT NULL COMMENT '请求追踪标识',
    ip_address VARCHAR(45) NOT NULL COMMENT '请求来源 IP 地址',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_admin_operation_logs_public_id (public_id),
    KEY idx_admin_operation_logs_admin_created (administrator_id, created_at),
    KEY idx_admin_operation_logs_event_created (event_type, created_at),
    KEY idx_admin_operation_logs_ip_created (ip_address, created_at),
    CONSTRAINT fk_admin_operation_logs_administrator
        FOREIGN KEY (administrator_id) REFERENCES administrators (id)
) ENGINE=InnoDB COMMENT='管理员认证与高风险操作日志';
