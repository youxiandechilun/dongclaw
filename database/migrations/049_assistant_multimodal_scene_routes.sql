-- 为十个 dong虾基础场景补齐图片理解、图片生成和视频生成路由。
-- 已有的三条全局多模态路由继续保留，供历史任务与旧客户端兼容。
USE dongclaw;

INSERT INTO ai_scene_routes (
    public_id, scene_code, route_version, status, required_capability,
    primary_model_id, fallback_model_id, maximum_retries,
    task_timeout_seconds, published_at, created_by
)
SELECT
    CONCAT('01KCAPRT', LPAD(base_scene.sequence_no * 10 + capability.sequence_no, 18, '0')),
    CONCAT(base_scene.scene_code, '_', capability.capability_code),
    (
        SELECT COALESCE(MAX(existing.route_version), 0) + 1
        FROM ai_scene_routes existing
        WHERE existing.scene_code = CONCAT(
            base_scene.scene_code, '_', capability.capability_code)
    ),
    'ACTIVE', capability.capability_code,
    source_route.primary_model_id, source_route.fallback_model_id,
    source_route.maximum_retries, capability.timeout_seconds,
    CURRENT_TIMESTAMP(3), administrator.id
FROM (
    SELECT 1 AS sequence_no, 'DOCUMENT_WORK' AS scene_code
    UNION ALL SELECT 2, 'SPREADSHEET_WORK'
    UNION ALL SELECT 3, 'FINANCE_WORK'
    UNION ALL SELECT 4, 'CODE_WORK'
    UNION ALL SELECT 5, 'PRESENTATION_WORK'
    UNION ALL SELECT 6, 'RESEARCH_WORK'
    UNION ALL SELECT 7, 'PLANNING_WORK'
    UNION ALL SELECT 8, 'COMMUNICATION_WORK'
    UNION ALL SELECT 9, 'TRANSLATION_WORK'
    UNION ALL SELECT 10, 'CREATIVE_WORK'
) base_scene
CROSS JOIN (
    SELECT 1 AS sequence_no, 'IMAGE_UNDERSTANDING' AS capability_code,
           300 AS timeout_seconds
    UNION ALL SELECT 2, 'IMAGE_GENERATION', 300
    UNION ALL SELECT 3, 'VIDEO_GENERATION', 1800
) capability
INNER JOIN ai_scene_routes source_route
    ON source_route.scene_code = capability.capability_code
   AND source_route.status = 'ACTIVE'
INNER JOIN (
    SELECT MIN(id) AS id
    FROM administrators
    WHERE status = 'ACTIVE'
) administrator ON administrator.id IS NOT NULL
WHERE NOT EXISTS (
    SELECT 1
    FROM ai_scene_routes active_route
    WHERE active_route.scene_code = CONCAT(
        base_scene.scene_code, '_', capability.capability_code)
      AND active_route.status = 'ACTIVE'
);

-- 管理员后来新增并用于自定义 dong虾的文本场景，也复用当前全局多模态模型补齐路由。
INSERT INTO ai_scene_routes (
    public_id, scene_code, route_version, status, required_capability,
    primary_model_id, fallback_model_id, maximum_retries,
    task_timeout_seconds, published_at, created_by
)
SELECT
    LEFT(CONCAT('01KCAP', UPPER(SHA2(CONCAT(
        base_route.scene_code, ':', capability.capability_code), 256))), 26),
    CONCAT(base_route.scene_code, '_', capability.capability_code),
    (
        SELECT COALESCE(MAX(existing.route_version), 0) + 1
        FROM ai_scene_routes existing
        WHERE existing.scene_code = CONCAT(
            base_route.scene_code, '_', capability.capability_code)
    ),
    'ACTIVE', capability.capability_code,
    source_route.primary_model_id, source_route.fallback_model_id,
    source_route.maximum_retries, capability.timeout_seconds,
    CURRENT_TIMESTAMP(3), administrator.id
FROM ai_scene_routes base_route
CROSS JOIN (
    SELECT 'IMAGE_UNDERSTANDING' AS capability_code, 300 AS timeout_seconds
    UNION ALL SELECT 'IMAGE_GENERATION', 300
    UNION ALL SELECT 'VIDEO_GENERATION', 1800
) capability
INNER JOIN ai_scene_routes source_route
    ON source_route.scene_code = capability.capability_code
   AND source_route.status = 'ACTIVE'
INNER JOIN (
    SELECT MIN(id) AS id
    FROM administrators
    WHERE status = 'ACTIVE'
) administrator ON administrator.id IS NOT NULL
WHERE base_route.status = 'ACTIVE'
  AND base_route.required_capability = 'TEXT_GENERATION'
  AND CHAR_LENGTH(base_route.scene_code) <= 43
  AND NOT EXISTS (
      SELECT 1
      FROM ai_scene_routes active_route
      WHERE active_route.scene_code = CONCAT(
          base_route.scene_code, '_', capability.capability_code)
        AND active_route.status = 'ACTIVE'
  );
