-- 为尚未配置的自定义 dong虾创建向导写入一套可运行的默认配置。
-- 已有管理员配置时不覆盖；向导和新建助手默认使用沟通场景的活动路由与积分规则。
USE dongclaw;

INSERT INTO custom_assistant_creation_settings (
    singleton_key,
    scene_route_id,
    billing_rule_id,
    runtime_scene_route_id,
    runtime_billing_rule_id,
    maximum_turns,
    maximum_output_units,
    request_timeout_seconds,
    estimated_points,
    avatar_free_regenerations,
    updated_by,
    version
)
SELECT
    1,
    route.id,
    billing.id,
    route.id,
    billing.id,
    8,
    4096,
    LEAST(route.task_timeout_seconds, 120),
    billing.reserved_points,
    3,
    administrator.id,
    0
FROM ai_scene_routes route
INNER JOIN point_billing_rules billing
    ON billing.scene_code = route.scene_code
   AND billing.rule_key = 'OFFICIAL_COMMUNICATION_STANDARD'
   AND billing.status = 'ACTIVE'
INNER JOIN administrators administrator
    ON administrator.status = 'ACTIVE'
WHERE route.scene_code = 'COMMUNICATION_WORK'
  AND route.status = 'ACTIVE'
  AND route.required_capability = 'TEXT_GENERATION'
  AND NOT EXISTS (
      SELECT 1
      FROM custom_assistant_creation_settings configured
      WHERE configured.singleton_key = 1
  )
ORDER BY administrator.id
LIMIT 1;
