ALTER TABLE point_billing_rules
    ADD COLUMN display_name VARCHAR(80) NOT NULL COMMENT '管理员可读的中文积分规则名称'
        AFTER rule_key;

