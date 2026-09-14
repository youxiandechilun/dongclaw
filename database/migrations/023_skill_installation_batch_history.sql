-- 保留 Skill 安装与更新批次的不可变目标和步骤历史。
USE dongclaw;

-- 允许首次执行在最终 ALTER 失败后安全重试；成功迁移不会进入此清理分支。
DROP PROCEDURE IF EXISTS repair_partial_skill_batch_history_023;
DELIMITER $$
CREATE PROCEDURE repair_partial_skill_batch_history_023()
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = DATABASE()
          AND table_name = 'skill_installation_steps'
          AND column_name = 'batch_id'
    ) AND NOT EXISTS (
        SELECT 1 FROM information_schema.table_constraints
        WHERE constraint_schema = DATABASE()
          AND table_name = 'skill_installation_steps'
          AND constraint_name = 'fk_skill_installation_steps_batch'
    ) THEN
        ALTER TABLE skill_installation_steps DROP COLUMN batch_id;
    END IF;
    IF EXISTS (
        SELECT 1 FROM information_schema.tables
        WHERE table_schema = DATABASE()
          AND table_name = 'skill_installation_batch_items'
    ) AND NOT EXISTS (
        SELECT 1 FROM information_schema.table_constraints
        WHERE constraint_schema = DATABASE()
          AND table_name = 'skill_installation_steps'
          AND constraint_name = 'fk_skill_installation_steps_batch'
    ) THEN
        DROP TABLE skill_installation_batch_items;
    END IF;
END$$
DELIMITER ;
CALL repair_partial_skill_batch_history_023();
DROP PROCEDURE repair_partial_skill_batch_history_023;

CREATE TABLE skill_installation_batch_items (
    batch_id BIGINT UNSIGNED NOT NULL COMMENT '安装批次内部主键',
    installation_id BIGINT UNSIGNED NOT NULL COMMENT '安装明细内部主键',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '关联创建时间',
    PRIMARY KEY (batch_id, installation_id),
    KEY idx_skill_batch_items_installation (installation_id, batch_id),
    CONSTRAINT fk_skill_batch_items_batch
        FOREIGN KEY (batch_id) REFERENCES skill_installation_batches (id),
    CONSTRAINT fk_skill_batch_items_installation
        FOREIGN KEY (installation_id) REFERENCES skill_installations (id)
) ENGINE=InnoDB COMMENT='Skill 安装批次不可变目标明细';

INSERT INTO skill_installation_batch_items (batch_id, installation_id)
SELECT DISTINCT batch_id, id
FROM skill_installations;

ALTER TABLE skill_installation_steps
    ADD COLUMN batch_id BIGINT UNSIGNED NULL
        COMMENT '所属安装批次内部主键' AFTER id;

UPDATE skill_installation_steps step
INNER JOIN skill_installations installation
    ON installation.id = step.installation_id
SET step.batch_id = installation.batch_id;

ALTER TABLE skill_installation_steps
    MODIFY COLUMN batch_id BIGINT UNSIGNED NOT NULL
        COMMENT '所属安装批次内部主键',
    DROP INDEX uk_skill_installation_steps_order,
    ADD UNIQUE KEY uk_skill_installation_steps_batch_order (
        batch_id, installation_id, step_order
    ),
    ADD KEY idx_skill_installation_steps_installation (installation_id),
    ADD KEY idx_skill_installation_steps_batch (batch_id, step_order),
    ADD CONSTRAINT fk_skill_installation_steps_batch
        FOREIGN KEY (batch_id) REFERENCES skill_installation_batches (id);
