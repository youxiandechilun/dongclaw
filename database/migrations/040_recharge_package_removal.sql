-- 充值套餐允许草稿、已发布和已下架状态删除；有历史订单时使用 REMOVED 保留账务关联。
USE dongclaw;

ALTER TABLE recharge_packages
    MODIFY COLUMN status VARCHAR(32) NOT NULL DEFAULT 'DRAFT'
        COMMENT '套餐状态：DRAFT、ACTIVE、DISABLED、REMOVED';
