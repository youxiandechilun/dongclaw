-- 为客户端多模态任务保存短期图片输入，并增加媒体能力积分规则。
-- 图片输入只用于已确认任务，执行完成后由服务清除二进制正文。
USE dongclaw;

CREATE TABLE ai_task_media_inputs (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '内部主键',
    task_id BIGINT UNSIGNED NOT NULL COMMENT '所属 AI 任务',
    material_id CHAR(36) NOT NULL COMMENT 'U 盘本地资料 UUID',
    file_name VARCHAR(180) NOT NULL COMMENT '原始文件名',
    mime_type VARCHAR(64) NOT NULL COMMENT '经服务端校验的图片 MIME',
    content LONGBLOB NULL COMMENT '任务期内短期图片正文',
    content_sha256 CHAR(64) NOT NULL COMMENT '图片摘要',
    size_bytes BIGINT UNSIGNED NOT NULL COMMENT '图片字节数',
    cleared_at DATETIME(3) NULL COMMENT '执行完成后的清除时间',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_ai_task_media_material (task_id, material_id),
    KEY idx_ai_task_media_created (created_at),
    CONSTRAINT fk_ai_task_media_task FOREIGN KEY (task_id) REFERENCES ai_tasks (id),
    CONSTRAINT ck_ai_task_media_size CHECK (size_bytes BETWEEN 1 AND 8388608),
    CONSTRAINT ck_ai_task_media_retention CHECK (
        (content IS NOT NULL AND cleared_at IS NULL)
        OR (content IS NULL AND cleared_at IS NOT NULL)
    )
) ENGINE=InnoDB COMMENT='AI 任务短期图片输入';

INSERT INTO point_billing_rules (
    public_id, rule_key, display_name, scene_code, rule_version, status,
    reserved_points, base_points, input_units_per_point, output_units_per_point,
    image_points, video_second_points, maximum_settled_points,
    failure_charge_points, published_at, created_by
)
SELECT seed.public_id, seed.rule_key, seed.display_name, seed.scene_code, 1, 'ACTIVE',
       seed.reserved_points, 0, NULL, NULL, seed.image_points,
       seed.video_second_points, seed.maximum_points, 0, CURRENT_TIMESTAMP(3), admin.id
FROM (
    SELECT '01K2B7R000000000000000000B' AS public_id,
           'MEDIA_IMAGE_GENERATION_STANDARD' AS rule_key,
           '图片生成标准积分规则' AS display_name,
           'IMAGE_GENERATION' AS scene_code,
           500 AS reserved_points, 500 AS image_points,
           NULL AS video_second_points, 500 AS maximum_points
    UNION ALL
    SELECT '01K2B7R000000000000000000C',
           'MEDIA_VIDEO_GENERATION_STANDARD', '视频生成标准积分规则',
           'VIDEO_GENERATION', 1000, NULL, 100, 1000
) seed
INNER JOIN (SELECT MIN(id) AS id FROM administrators) admin ON admin.id IS NOT NULL
WHERE NOT EXISTS (
    SELECT 1 FROM point_billing_rules existing
    WHERE existing.rule_key = seed.rule_key
);
