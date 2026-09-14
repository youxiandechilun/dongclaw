-- 官方 dong虾 是客户端内置助手，不是可以安装到自定义 dong虾的大厅 Skill。
-- 按官方助手所有历史配置名称逻辑删除误发布记录，保留版本和审计数据。
USE dongclaw;

UPDATE skills skill
SET skill.status = 'REMOVED',
    skill.removed_at = COALESCE(skill.removed_at, CURRENT_TIMESTAMP(3)),
    skill.version = skill.version + 1
WHERE skill.status <> 'REMOVED'
  AND EXISTS (
      SELECT 1
      FROM official_assistant_versions assistant_version
      WHERE assistant_version.name = skill.name
  );
