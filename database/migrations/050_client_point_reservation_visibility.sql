-- 客户端只展示最终实际积分变动；文本任务预留按 200k 上下文与最大输出重新收敛。
-- 输入每 1333 单位 1 积分、输出每 266 单位 1 积分时，200 积分已包含约 20% 安全余量。
USE dongclaw;

UPDATE point_billing_rules
SET reserved_points = 200,
    maximum_settled_points = 200,
    version = version + 1
WHERE status = 'ACTIVE'
  AND rule_key LIKE 'OFFICIAL\_%\_STANDARD'
  AND (reserved_points <> 200 OR maximum_settled_points <> 200);

UPDATE custom_assistant_creation_settings settings
INNER JOIN point_billing_rules billing
    ON billing.id = settings.billing_rule_id
   AND billing.status = 'ACTIVE'
SET settings.estimated_points = billing.reserved_points,
    settings.version = settings.version + 1
WHERE settings.estimated_points <> billing.reserved_points;

DROP TEMPORARY TABLE IF EXISTS wizard_reservation_adjustments;
CREATE TEMPORARY TABLE wizard_reservation_adjustments AS
SELECT wizard.id AS wizard_id,
       wizard.public_id AS wizard_public_id,
       account.id AS account_id,
       wizard.estimated_points - 200 AS released_points
FROM assistant_wizard_sessions wizard
INNER JOIN point_accounts account ON account.user_id = wizard.user_id
WHERE wizard.status = 'ACTIVE'
  AND wizard.estimated_points > 200
  AND account.frozen_points >= wizard.estimated_points - 200;

START TRANSACTION;

UPDATE point_accounts account
INNER JOIN wizard_reservation_adjustments adjustment
    ON adjustment.account_id = account.id
SET account.available_points = account.available_points + adjustment.released_points,
    account.frozen_points = account.frozen_points - adjustment.released_points,
    account.version = account.version + 1;

INSERT INTO point_transactions (
    public_id, account_id, transaction_type, points_delta,
    balance_after, business_reference, description, source
)
SELECT LEFT(UPPER(REPLACE(UUID(), '-', '')), 26),
       account.id,
       'TASK_REFUND',
       adjustment.released_points,
       account.available_points,
       CONCAT('ASSISTANT_WIZARD_RESERVE_ADJ:', adjustment.wizard_public_id),
       '创建向导预留额度调整',
       'TASK'
FROM wizard_reservation_adjustments adjustment
INNER JOIN point_accounts account ON account.id = adjustment.account_id;

UPDATE assistant_wizard_sessions wizard
INNER JOIN wizard_reservation_adjustments adjustment
    ON adjustment.wizard_id = wizard.id
SET wizard.estimated_points = 200,
    wizard.version = wizard.version + 1;

COMMIT;

DROP TEMPORARY TABLE wizard_reservation_adjustments;
