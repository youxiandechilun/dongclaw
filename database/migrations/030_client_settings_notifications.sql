-- 建立用户偏好与通知中心，补齐客户端设置域的云端持久化数据。
USE dongclaw;

CREATE TABLE user_preferences (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外偏好编号',
    user_id BIGINT UNSIGNED NOT NULL COMMENT '所属用户',
    language VARCHAR(16) NOT NULL DEFAULT 'zh-CN' COMMENT '界面语言',
    auto_detect_device_on_startup BOOLEAN NOT NULL DEFAULT TRUE COMMENT '启动时检测 U 盘',
    launch_on_system_startup BOOLEAN NOT NULL DEFAULT FALSE COMMENT '系统启动时启动客户端',
    notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE COMMENT '是否启用通知',
    default_delivery_format VARCHAR(32) NOT NULL DEFAULT 'ORIGINAL' COMMENT '默认成果交付格式',
    interface_scale VARCHAR(16) NOT NULL DEFAULT 'MEDIUM' COMMENT '界面缩放档位',
    assistant_tree_accordion BOOLEAN NOT NULL DEFAULT TRUE COMMENT '助手树是否手风琴展开',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_preferences_public_id (public_id),
    UNIQUE KEY uk_user_preferences_user (user_id),
    CONSTRAINT fk_user_preferences_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT ck_user_preferences_scale
        CHECK (interface_scale IN ('SMALL', 'MEDIUM', 'LARGE'))
) ENGINE=InnoDB COMMENT='用户客户端偏好';

CREATE TABLE user_notifications (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外通知编号',
    user_id BIGINT UNSIGNED NOT NULL COMMENT '接收用户',
    category VARCHAR(24) NOT NULL COMMENT '通知类别',
    title VARCHAR(160) NOT NULL COMMENT '通知标题',
    body VARCHAR(2000) NOT NULL COMMENT '通知正文',
    target_session_id BIGINT UNSIGNED NULL COMMENT '目标会话',
    target_task_id BIGINT UNSIGNED NULL COMMENT '目标 AI 任务',
    read_at DATETIME(3) NULL COMMENT '已读时间',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_notifications_public_id (public_id),
    KEY idx_user_notifications_user_created (user_id, created_at),
    KEY idx_user_notifications_user_unread (user_id, read_at, created_at),
    CONSTRAINT fk_user_notifications_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_user_notifications_session
        FOREIGN KEY (target_session_id) REFERENCES chat_sessions (id) ON DELETE SET NULL,
    CONSTRAINT fk_user_notifications_task
        FOREIGN KEY (target_task_id) REFERENCES ai_tasks (id) ON DELETE SET NULL,
    CONSTRAINT ck_user_notifications_category
        CHECK (category IN ('TASK', 'ACCOUNT', 'ANNOUNCEMENT'))
) ENGINE=InnoDB COMMENT='用户通知中心';
