-- 官方 dong虾首版文本积分规则。
-- 兑换关系：1 元 = 100 积分；目标毛利率 60%。
-- 参考上游成本：输入 6 元/百万 Token、输出 30 元/百万 Token。
-- 向上取整后：输入每 666 Token 计 1 积分，输出每 133 Token 计 1 积分。
-- 图片和视频尚未完成真实执行与分规格计价，因此不在本迁移中填写推测值。

INSERT INTO point_billing_rules (
    public_id, rule_key, display_name, scene_code, rule_version, status,
    reserved_points, base_points, input_units_per_point, output_units_per_point,
    image_points, video_second_points, maximum_settled_points,
    failure_charge_points, published_at, created_by
)
SELECT seed.public_id, seed.rule_key, seed.display_name, seed.scene_code, 1, 'ACTIVE',
       500, 0, 666, 133, NULL, NULL, 10000, 0, CURRENT_TIMESTAMP(3), admin.id
FROM (
    SELECT '01K2B7R0000000000000000001' AS public_id,
           'OFFICIAL_DOCUMENT_STANDARD' AS rule_key,
           '文档工作标准积分规则' AS display_name,
           'DOCUMENT_WORK' AS scene_code
    UNION ALL
    SELECT '01K2B7R0000000000000000002', 'OFFICIAL_SPREADSHEET_STANDARD',
           '表格工作标准积分规则', 'SPREADSHEET_WORK'
    UNION ALL
    SELECT '01K2B7R0000000000000000003', 'OFFICIAL_FINANCE_STANDARD',
           '财务工作标准积分规则', 'FINANCE_WORK'
    UNION ALL
    SELECT '01K2B7R0000000000000000004', 'OFFICIAL_CODE_STANDARD',
           '编程工作标准积分规则', 'CODE_WORK'
    UNION ALL
    SELECT '01K2B7R0000000000000000005', 'OFFICIAL_PRESENTATION_STANDARD',
           '演示工作标准积分规则', 'PRESENTATION_WORK'
    UNION ALL
    SELECT '01K2B7R0000000000000000006', 'OFFICIAL_RESEARCH_STANDARD',
           '研究工作标准积分规则', 'RESEARCH_WORK'
    UNION ALL
    SELECT '01K2B7R0000000000000000007', 'OFFICIAL_PLANNING_STANDARD',
           '策划工作标准积分规则', 'PLANNING_WORK'
    UNION ALL
    SELECT '01K2B7R0000000000000000008', 'OFFICIAL_COMMUNICATION_STANDARD',
           '沟通工作标准积分规则', 'COMMUNICATION_WORK'
    UNION ALL
    SELECT '01K2B7R0000000000000000009', 'OFFICIAL_TRANSLATION_STANDARD',
           '翻译工作标准积分规则', 'TRANSLATION_WORK'
    UNION ALL
    SELECT '01K2B7R000000000000000000A', 'OFFICIAL_CREATIVE_STANDARD',
           '创意工作标准积分规则', 'CREATIVE_WORK'
) seed
INNER JOIN (
    SELECT MIN(id) AS id FROM administrators
) admin ON admin.id IS NOT NULL
WHERE NOT EXISTS (
    SELECT 1 FROM point_billing_rules existing
    WHERE existing.rule_key = seed.rule_key
);
