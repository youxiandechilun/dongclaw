-- 开发者登录只在首次创建账户时写入初始积分，不应在每次登录或服务重启后补满余额。
-- 当前开发示例账户按初始 100000 积分和真实业务流水重新计算可用余额。
USE dongclaw;

UPDATE point_accounts account
INNER JOIN users user_account
    ON user_account.id = account.user_id
   AND user_account.phone = '13900000001'
LEFT JOIN (
    SELECT transaction.account_id,
           COALESCE(SUM(CASE
               WHEN transaction.transaction_type IN (
                   'RECHARGE', 'GIFT', 'ADMIN_ADJUSTMENT',
                   'TASK_SETTLEMENT', 'RECHARGE_REFUND'
               ) THEN transaction.points_delta
               WHEN transaction.transaction_type = 'TASK_REFUND'
                    AND transaction.business_reference LIKE 'AI_TASK_REFUND:%'
                   THEN transaction.points_delta
               ELSE 0
           END), 0) AS actual_delta
    FROM point_transactions transaction
    GROUP BY transaction.account_id
) actual ON actual.account_id = account.id
SET account.available_points = GREATEST(
        0,
        100000 + COALESCE(actual.actual_delta, 0) - account.frozen_points
    ),
    account.version = account.version + 1
WHERE account.available_points <> GREATEST(
    0,
    100000 + COALESCE(actual.actual_delta, 0) - account.frozen_points
);
