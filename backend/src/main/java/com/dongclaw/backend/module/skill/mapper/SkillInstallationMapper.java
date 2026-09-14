package com.dongclaw.backend.module.skill.mapper;

import com.dongclaw.backend.module.skill.model.command.SkillInstallationCommands;
import com.dongclaw.backend.module.skill.model.record.SkillInstallationRecords;
import com.dongclaw.backend.module.skill.mapper.provider.SkillInstallationSqlProvider;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.SelectProvider;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface SkillInstallationMapper {

    @SelectProvider(type = SkillInstallationSqlProvider.class, method = "listTargets")
    List<SkillInstallationRecords.Target> listTargets(@Param("userId") long userId);

    @SelectProvider(type = SkillInstallationSqlProvider.class, method = "findTarget")
    SkillInstallationRecords.Target findTarget(
            @Param("userId") long userId,
            @Param("publicId") String publicId);

    @Select("""
            SELECT COUNT(*)
            FROM skill_version_relations relation
            LEFT JOIN skill_installations installed
                ON installed.assistant_target_key = #{assistantTargetKey}
               AND installed.skill_id = relation.related_skill_id
               AND installed.status = 'ACTIVE' AND installed.enabled = TRUE
            WHERE relation.skill_version_id = #{versionId}
              AND relation.relation_type = 'DEPENDENCY' AND installed.id IS NULL
            """)
    long countMissingDependencies(
            @Param("versionId") long versionId,
            @Param("assistantTargetKey") String assistantTargetKey);

    @Select("""
            SELECT conflict.public_id AS skill_public_id,
                   conflict.name AS skill_name, NULL AS overlapping_capability
            FROM skill_version_relations relation
            INNER JOIN skill_installations installed
                ON installed.assistant_target_key = #{assistantTargetKey}
               AND installed.skill_id = relation.related_skill_id
               AND installed.status IN ('ACTIVE', 'DISABLED')
            INNER JOIN skills conflict ON conflict.id = installed.skill_id
            WHERE relation.skill_version_id = #{versionId}
              AND relation.relation_type = 'CONFLICT'
            UNION ALL
            SELECT installed_skill.public_id, installed_skill.name, NULL
            FROM skill_installations installed
            INNER JOIN skill_version_relations relation
                ON relation.skill_version_id = installed.skill_version_id
               AND relation.related_skill_id = #{skillId}
               AND relation.relation_type = 'CONFLICT'
            INNER JOIN skills installed_skill ON installed_skill.id = installed.skill_id
            WHERE installed.assistant_target_key = #{assistantTargetKey}
              AND installed.status IN ('ACTIVE', 'DISABLED')
            LIMIT 1
            """)
    SkillInstallationRecords.Conflict findConflict(
            @Param("versionId") long versionId,
            @Param("skillId") long skillId,
            @Param("assistantTargetKey") String assistantTargetKey);

    @Select("""
            SELECT COUNT(*) FROM skill_installations
            WHERE assistant_target_key = #{assistantTargetKey} AND skill_id = #{skillId}
              AND status IN ('RUNNING', 'ACTIVE', 'DISABLED')
            """)
    long countActiveInstallation(
            @Param("assistantTargetKey") String assistantTargetKey,
            @Param("skillId") long skillId);

    @Select("""
            SELECT skill_version_id FROM skill_installations
            WHERE assistant_target_key = #{assistantTargetKey} AND skill_id = #{skillId}
              AND status IN ('ACTIVE', 'DISABLED')
            ORDER BY updated_at DESC, id DESC LIMIT 1
            """)
    Long findInstalledVersionId(
            @Param("assistantTargetKey") String assistantTargetKey,
            @Param("skillId") long skillId);

    @Insert("""
            INSERT IGNORE INTO skill_installation_batches (
                public_id, user_id, skill_id, skill_version_id,
                idempotency_key_hash, request_fingerprint
            ) VALUES (
                #{publicId}, #{userId}, #{skillId}, #{skillVersionId},
                #{idempotencyKeyHash}, #{requestFingerprint}
            )
            """)
    int insertBatch(SkillInstallationCommands.CreateBatch creation);

    @Select("SELECT id FROM skill_installation_batches WHERE public_id = #{publicId}")
    Long findBatchId(@Param("publicId") String publicId);

    @Select(SkillInstallationSqlProvider.BATCH_FIELDS + " WHERE b.user_id = #{userId} AND b.public_id = #{publicId} GROUP BY b.id")
    SkillInstallationRecords.Batch findBatch(
            @Param("userId") long userId,
            @Param("publicId") String publicId);

    @Select(SkillInstallationSqlProvider.BATCH_FIELDS + " WHERE b.user_id = #{userId} AND b.public_id = #{publicId}"
            + " GROUP BY b.id FOR UPDATE")
    SkillInstallationRecords.Batch findBatchForUpdate(
            @Param("userId") long userId,
            @Param("publicId") String publicId);

    @Select(SkillInstallationSqlProvider.BATCH_FIELDS + " WHERE b.user_id = #{userId} AND b.idempotency_key_hash = #{hash} GROUP BY b.id")
    SkillInstallationRecords.Batch findBatchByHash(
            @Param("userId") long userId,
            @Param("hash") String hash);

    @Insert("""
            INSERT IGNORE INTO skill_installations (
                public_id, batch_id, user_id, assistant_type,
                official_assistant_id, custom_assistant_id,
                skill_id, skill_version_id, status, enabled
            ) VALUES (
                #{publicId}, #{batchId}, #{userId}, #{assistantType},
                #{officialAssistantId}, #{customAssistantId},
                #{skillId}, #{skillVersionId}, 'RUNNING', FALSE
            )
            """)
    int insertInstallation(SkillInstallationCommands.CreateInstallation creation);

    @Select("SELECT id FROM skill_installations WHERE public_id = #{publicId}")
    Long findInstallationId(@Param("publicId") String publicId);

    @Insert("""
            INSERT INTO skill_installation_batch_items (batch_id, installation_id)
            VALUES (#{batchId}, #{installationId})
            """)
    int insertBatchItem(
            @Param("batchId") long batchId,
            @Param("installationId") long installationId);

    @Update("""
            UPDATE skill_installations
            SET batch_id = #{batchId}, pending_skill_version_id = #{pendingVersionId},
                resume_status = status, status = 'RUNNING', enabled = FALSE,
                version = version + 1
            WHERE id = #{id} AND user_id = #{userId}
              AND status IN ('ACTIVE', 'DISABLED') AND version = #{version}
            """)
    int beginUpdate(
            @Param("id") long id,
            @Param("userId") long userId,
            @Param("version") long version,
            @Param("batchId") long batchId,
            @Param("pendingVersionId") long pendingVersionId);

    @Insert("""
            INSERT INTO skill_installation_steps (
                batch_id, installation_id, step_order,
                step_code, status, progress_percent
            ) VALUES (
                #{batchId}, #{installationId}, #{stepOrder},
                #{stepCode}, #{status}, #{progressPercent}
            )
            """)
    int insertStep(SkillInstallationCommands.CreateStep creation);

    @Select("""
            SELECT step.step_code, step.status, step.progress_percent
            FROM skill_installation_steps step
            WHERE step.batch_id = #{batchId}
              AND step.installation_id = (
                  SELECT MIN(candidate.installation_id)
                  FROM skill_installation_batch_items candidate
                  WHERE candidate.batch_id = #{batchId}
              )
            ORDER BY step.step_order
            """)
    List<SkillInstallationRecords.Step> listBatchSteps(@Param("batchId") long batchId);

    @Update("""
            UPDATE skill_installation_steps step
            SET step.status = 'SUCCEEDED', step.progress_percent = 100
            WHERE step.batch_id = #{batchId}
            """)
    int completeSteps(@Param("batchId") long batchId);

    @Update("""
            UPDATE skill_installation_batches
            SET status = 'SUCCEEDED', completed_at = #{now}, version = version + 1
            WHERE id = #{id} AND status = 'RUNNING' AND version = #{version}
            """)
    int completeBatch(
            @Param("id") long id,
            @Param("version") long version,
            @Param("now") OffsetDateTime now);

    @Update("""
            UPDATE skill_installations
            SET skill_version_id = COALESCE(pending_skill_version_id, skill_version_id),
                status = COALESCE(resume_status, 'ACTIVE'),
                enabled = CASE WHEN resume_status IS NULL OR resume_status = 'ACTIVE'
                    THEN TRUE ELSE FALSE END,
                pending_skill_version_id = NULL, resume_status = NULL,
                installed_package_sha256 = #{sha256}, completed_at = #{now},
                version = version + 1
            WHERE status = 'RUNNING' AND EXISTS (
                SELECT 1 FROM skill_installation_batch_items item
                WHERE item.batch_id = #{batchId}
                  AND item.installation_id = skill_installations.id
            )
            """)
    int completeInstallations(
            @Param("batchId") long batchId,
            @Param("sha256") String sha256,
            @Param("now") OffsetDateTime now);

    @Select("""
            SELECT installation.custom_assistant_id
            FROM skill_installation_batch_items item
            INNER JOIN skill_installations installation
                ON installation.id = item.installation_id
            WHERE item.batch_id = #{batchId}
              AND installation.custom_assistant_id IS NOT NULL
            ORDER BY installation.custom_assistant_id
            """)
    List<SkillInstallationRecords.BatchTarget> listBatchCustomAssistantTargets(
            @Param("batchId") long batchId);

    @Update("""
            UPDATE custom_assistants assistant
            SET installed_skill_count = (
                SELECT COUNT(*) FROM skill_installations installation
                WHERE installation.custom_assistant_id = assistant.id
                  AND installation.status IN ('ACTIVE', 'DISABLED')
            )
            WHERE assistant.id = #{assistantId}
            """)
    int refreshAssistantCount(@Param("assistantId") long assistantId);

    @Update("""
            UPDATE skill_installation_batches
            SET status = 'CANCELLED', completed_at = #{now}, version = version + 1
            WHERE id = #{id} AND status = 'RUNNING' AND version = #{version}
            """)
    int cancelBatch(
            @Param("id") long id,
            @Param("version") long version,
            @Param("now") OffsetDateTime now);

    @Update("""
            UPDATE skill_installations
            SET status = COALESCE(resume_status, 'CANCELLED'),
                enabled = CASE WHEN resume_status = 'ACTIVE' THEN TRUE ELSE FALSE END,
                pending_skill_version_id = NULL, resume_status = NULL,
                version = version + 1
            WHERE status = 'RUNNING' AND EXISTS (
                SELECT 1 FROM skill_installation_batch_items item
                WHERE item.batch_id = #{batchId}
                  AND item.installation_id = skill_installations.id
            )
            """)
    int cancelInstallations(@Param("batchId") long batchId);

    @Update("""
            UPDATE skill_installation_steps step
            SET step.status = 'FAILED'
            WHERE step.batch_id = #{batchId} AND step.status <> 'SUCCEEDED'
            """)
    int failPendingSteps(@Param("batchId") long batchId);

    @Select(SkillInstallationSqlProvider.INSTALLATION_FIELDS + " WHERE i.user_id = #{userId} AND i.public_id = #{publicId}")
    SkillInstallationRecords.Installation findInstallation(
            @Param("userId") long userId,
            @Param("publicId") String publicId);

    @Select(SkillInstallationSqlProvider.INSTALLATION_FIELDS + " WHERE i.user_id = #{userId}"
            + " AND i.assistant_type = 'CUSTOM' AND i.status IN ('ACTIVE', 'DISABLED')"
            + " ORDER BY assistant_name, s.name, i.id")
    List<SkillInstallationRecords.Installation> listInstalled(@Param("userId") long userId);

    @Select(SkillInstallationSqlProvider.INSTALLATION_FIELDS + " WHERE i.user_id = #{userId}"
            + " AND i.assistant_type = 'CUSTOM'"
            + " AND i.status IN ('RUNNING', 'ACTIVE', 'DISABLED')"
            + " ORDER BY assistant_name, s.name, i.id")
    List<SkillInstallationRecords.Installation> listCurrentAndUpdating(
            @Param("userId") long userId);

    @Select(SkillInstallationSqlProvider.INSTALLATION_FIELDS + " WHERE i.user_id = #{userId} AND i.skill_id = #{skillId}"
            + " AND i.assistant_type = 'CUSTOM' AND i.status IN ('ACTIVE', 'DISABLED')"
            + " ORDER BY i.updated_at DESC, i.id DESC LIMIT 1")
    SkillInstallationRecords.Installation findLatestInstalledSkill(
            @Param("userId") long userId,
            @Param("skillId") long skillId);

    @Update("""
            UPDATE skill_installations
            SET status = CASE WHEN #{enabled} THEN 'ACTIVE' ELSE 'DISABLED' END,
                enabled = #{enabled}, version = version + 1
            WHERE id = #{id} AND user_id = #{userId}
              AND status IN ('ACTIVE', 'DISABLED') AND version = #{version}
            """)
    int toggle(
            @Param("id") long id,
            @Param("userId") long userId,
            @Param("version") long version,
            @Param("enabled") boolean enabled);

    @Update("""
            UPDATE skill_installations
            SET status = 'UNINSTALLED', enabled = FALSE,
                uninstalled_at = #{now}, version = version + 1
            WHERE id = #{id} AND user_id = #{userId}
              AND status IN ('ACTIVE', 'DISABLED') AND version = #{version}
            """)
    int uninstall(
            @Param("id") long id,
            @Param("userId") long userId,
            @Param("version") long version,
            @Param("now") OffsetDateTime now);

    @Select("""
            SELECT COUNT(*) FROM skill_installations installation
            INNER JOIN skills skill ON skill.id = installation.skill_id
            WHERE installation.user_id = #{userId}
              AND installation.assistant_type = 'CUSTOM'
              AND installation.status IN ('ACTIVE', 'DISABLED')
              AND skill.current_version_id <> installation.skill_version_id
            """)
    long countUpdatable(@Param("userId") long userId);

    @Select("""
            SELECT COUNT(*) FROM skill_installations
            WHERE user_id = #{userId} AND assistant_type = 'CUSTOM'
              AND status IN ('ACTIVE', 'DISABLED')
            """)
    long countInstalled(@Param("userId") long userId);
}
