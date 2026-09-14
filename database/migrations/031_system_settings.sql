-- 建立可由管理员维护的系统基础设置，不预置业务配置记录。
USE dongclaw;

CREATE TABLE system_settings (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    public_id CHAR(26) NOT NULL COMMENT '对外设置编号',
    setting_group VARCHAR(64) NOT NULL COMMENT '设置分组',
    setting_key VARCHAR(128) NOT NULL COMMENT '稳定设置键',
    value_text VARCHAR(2000) NOT NULL COMMENT '设置值文本',
    description VARCHAR(500) NOT NULL COMMENT '设置用途说明',
    updated_by BIGINT UNSIGNED NOT NULL COMMENT '最近修改管理员',
    version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_system_settings_public_id (public_id),
    UNIQUE KEY uk_system_settings_group_key (setting_group, setting_key),
    KEY idx_system_settings_updated (updated_at, id),
    CONSTRAINT fk_system_settings_updater
        FOREIGN KEY (updated_by) REFERENCES administrators (id)
) ENGINE=InnoDB COMMENT='系统基础设置';
