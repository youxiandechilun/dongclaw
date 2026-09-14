-- 火山方舟模型成本与积分价格，取自 2026-08-17 官方“模型价格”文档。
-- 文档：https://www.volcengine.com/docs/82379/1544106
-- 积分换算：1 元 = 100 积分，目标毛利率 60%，用户积分 = 成本 / 0.4 * 100。
USE dongclaw;

UPDATE point_billing_rules
SET input_units_per_point = 1333,
    output_units_per_point = 266,
    version = version + 1
WHERE status = 'ACTIVE'
  AND rule_key LIKE 'OFFICIAL\_%\_STANDARD';

UPDATE point_billing_rules
SET reserved_points = 165,
    image_points = 165,
    maximum_settled_points = 165,
    version = version + 1
WHERE status = 'ACTIVE'
  AND rule_key = 'MEDIA_IMAGE_GENERATION_STANDARD';

UPDATE point_billing_rules
SET reserved_points = 9360,
    video_second_points = 936,
    maximum_settled_points = 9360,
    version = version + 1
WHERE status = 'ACTIVE'
  AND rule_key = 'MEDIA_VIDEO_GENERATION_STANDARD';

INSERT INTO ai_model_price_versions (
    public_id, model_id, price_version, status, currency,
    input_cost_per_million_minor, output_cost_per_million_minor,
    image_cost_minor, video_second_cost_minor,
    effective_at, published_at, created_by
)
SELECT seed.public_id, model.id, 1, 'ACTIVE', 'CNY',
       seed.input_minor, seed.output_minor, seed.image_minor,
       seed.video_second_minor, CURRENT_TIMESTAMP(3), CURRENT_TIMESTAMP(3), admin.id
FROM (
    SELECT '01K2B7P0000000000000000001' AS public_id,
           'VOLC_DOUBAO_SEED_21_PRO' AS model_key,
           300 AS input_minor, 1500 AS output_minor,
           NULL AS image_minor, NULL AS video_second_minor
    UNION ALL
    SELECT '01K2B7P0000000000000000002', 'VOLC_DOUBAO_SEED_21_TURBO',
           150, 750, NULL, NULL
    UNION ALL
    SELECT '01K2B7P0000000000000000003', 'VOLC_DEEPSEEK_V4_PRO',
           100, 1200, NULL, NULL
    UNION ALL
    SELECT '01K2B7P0000000000000000004', 'VOLC_GLM_52',
           200, 2800, NULL, NULL
    UNION ALL
    SELECT '01K2B7P0000000000000000005', 'VOLC_DOUBAO_SEED_21_VISION',
           300, 1500, NULL, NULL
    UNION ALL
    SELECT '01K2B7P0000000000000000006', 'VOLC_DOUBAO_SEEDREAM_50_PRO',
           NULL, NULL, 60, NULL
    UNION ALL
    SELECT '01K2B7P0000000000000000007', 'VOLC_DOUBAO_SEEDANCE_25',
           NULL, NULL, NULL, 374
) seed
INNER JOIN ai_models model
    ON model.model_key = seed.model_key AND model.status = 'ACTIVE'
INNER JOIN (SELECT MIN(id) AS id FROM administrators) admin ON admin.id IS NOT NULL
WHERE NOT EXISTS (
    SELECT 1 FROM ai_model_price_versions existing
    WHERE existing.model_id = model.id AND existing.status = 'ACTIVE'
);
