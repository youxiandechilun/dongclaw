-- 积分账户提供最多 20 积分的小额信用；文本任务仅初始预留 20，随后按流式用量追加冻结。
USE dongclaw;

ALTER TABLE point_accounts
    DROP CHECK ck_point_accounts_available;

ALTER TABLE point_accounts
    ADD CONSTRAINT ck_point_accounts_available CHECK (available_points >= -20);

UPDATE point_billing_rules
SET reserved_points = 20,
    version = version + 1
WHERE status = 'ACTIVE'
  AND rule_key LIKE 'OFFICIAL\_%\_STANDARD'
  AND reserved_points <> 20;

UPDATE custom_assistant_creation_settings settings
INNER JOIN point_billing_rules billing
    ON billing.id = settings.billing_rule_id
   AND billing.status = 'ACTIVE'
SET settings.estimated_points = billing.reserved_points,
    settings.version = settings.version + 1
WHERE settings.estimated_points <> billing.reserved_points;

DROP TEMPORARY TABLE IF EXISTS wizard_credit_adjustments;
CREATE TEMPORARY TABLE wizard_credit_adjustments AS
SELECT wizard.id AS wizard_id,
       wizard.public_id AS wizard_public_id,
       account.id AS account_id,
       wizard.estimated_points - 20 AS released_points
FROM assistant_wizard_sessions wizard
INNER JOIN point_accounts account ON account.user_id = wizard.user_id
WHERE wizard.status = 'ACTIVE'
  AND wizard.estimated_points > 20
  AND account.frozen_points >= wizard.estimated_points - 20;

START TRANSACTION;

UPDATE point_accounts account
INNER JOIN wizard_credit_adjustments adjustment
    ON adjustment.account_id = account.id
SET account.available_points = account.available_points + adjustment.released_points,
    account.frozen_points = account.frozen_points - adjustment.released_points,
    account.version = account.version + 1;

INSERT INTO point_transactions (
    public_id, account_id, transaction_type, points_delta,
    balance_after, business_reference, description, source
)
SELECT LEFT(UPPER(REPLACE(UUID(), '-', '')), 26),
       account.id, 'TASK_REFUND', adjustment.released_points,
       account.available_points,
       CONCAT('ASSISTANT_WIZARD_RESERVE_ADJ:', adjustment.wizard_public_id, ':052'),
       '创建向导预留额度调整', 'TASK'
FROM wizard_credit_adjustments adjustment
INNER JOIN point_accounts account ON account.id = adjustment.account_id;

UPDATE assistant_wizard_sessions wizard
INNER JOIN wizard_credit_adjustments adjustment
    ON adjustment.wizard_id = wizard.id
SET wizard.estimated_points = 20,
    wizard.version = wizard.version + 1;

COMMIT;

DROP TEMPORARY TABLE wizard_credit_adjustments;
