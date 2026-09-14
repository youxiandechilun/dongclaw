package com.dongclaw.backend.module.assistant.mapper;

import com.dongclaw.backend.module.assistant.model.manifest.OfficialAssistantManifestCreation;
import com.dongclaw.backend.module.assistant.model.manifest.OfficialAssistantManifestRecord;
import com.dongclaw.backend.module.assistant.model.official.OfficialAssistantRecord;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface OfficialAssistantManifestMapper {

    String MANIFEST_FIELDS = """
            SELECT manifest.id, manifest.public_id, manifest.manifest_version,
                   manifest.status, manifest.operation_type,
                   manifest.rollback_source_manifest_id,
                   source.public_id AS rollback_source_public_id,
                   manifest.idempotency_key_hash, manifest.request_fingerprint,
                   manifest.published_by, manifest.published_at,
                   COUNT(item.id) AS assistant_count,
                   manifest.created_at, manifest.updated_at
            FROM official_assistant_manifests manifest
            LEFT JOIN official_assistant_manifests source
                ON source.id = manifest.rollback_source_manifest_id
            LEFT JOIN official_assistant_manifest_items item ON item.manifest_id = manifest.id
            """;

    @Select("""
            SELECT version.id FROM official_assistant_versions version
            WHERE version.status = 'ACTIVE' ORDER BY version.id FOR UPDATE
            """)
    List<Long> lockActiveAssistantVersions();

    @Select("""
            SELECT COALESCE(MAX(manifest_version), 0)
            FROM official_assistant_manifests FOR UPDATE
            """)
    long maxVersionForUpdate();

    @Select(MANIFEST_FIELDS + " WHERE manifest.status = 'ACTIVE' GROUP BY manifest.id")
    OfficialAssistantManifestRecord findActive();

    @Select(MANIFEST_FIELDS
            + " WHERE manifest.idempotency_key_hash = #{hash} GROUP BY manifest.id")
    OfficialAssistantManifestRecord findByIdempotencyHash(@Param("hash") String hash);

    @Select(MANIFEST_FIELDS
            + " WHERE manifest.status = 'HISTORICAL'"
            + " GROUP BY manifest.id"
            + " ORDER BY manifest.manifest_version DESC LIMIT 1")
    OfficialAssistantManifestRecord findLatestHistorical();

    @Insert("""
            INSERT INTO official_assistant_manifests (
                public_id, manifest_version, status, operation_type,
                rollback_source_manifest_id, idempotency_key_hash, request_fingerprint,
                published_by, published_at
            ) VALUES (
                #{publicId}, #{manifestVersion}, #{status}, #{operationType},
                #{rollbackSourceManifestId}, #{idempotencyKeyHash}, #{requestFingerprint},
                #{publishedBy}, #{publishedAt}
            )
            """)
    int insert(OfficialAssistantManifestCreation creation);

    @Select("SELECT id FROM official_assistant_manifests WHERE public_id = #{publicId}")
    Long findIdByPublicId(@Param("publicId") String publicId);

    @Insert("""
            INSERT INTO official_assistant_manifest_items (
                manifest_id, assistant_version_id, sort_order
            )
            SELECT #{manifestId}, version.id, version.sort_order
            FROM official_assistant_versions version
            WHERE version.status = 'ACTIVE'
            ORDER BY version.sort_order, version.id
            """)
    int insertCurrentActiveItems(@Param("manifestId") long manifestId);

    @Insert("""
            INSERT INTO official_assistant_manifest_items (
                manifest_id, assistant_version_id, sort_order
            )
            SELECT #{targetManifestId}, assistant_version_id, sort_order
            FROM official_assistant_manifest_items
            WHERE manifest_id = #{sourceManifestId}
            ORDER BY sort_order, id
            """)
    int copyItems(
            @Param("sourceManifestId") long sourceManifestId,
            @Param("targetManifestId") long targetManifestId);

    @Update("""
            UPDATE official_assistant_manifests
            SET status = 'HISTORICAL'
            WHERE status = 'ACTIVE'
            """)
    int deactivateCurrent();

    @Update("""
            UPDATE official_assistant_manifests SET status = 'ACTIVE'
            WHERE id = #{id} AND status = 'PROCESSING'
            """)
    int activate(@Param("id") long id);

    @Select("""
            SELECT version.id,
                   version.public_id AS configuration_public_id,
                   version.assistant_id, assistant.public_id AS assistant_public_id,
                   assistant.assistant_code, version.configuration_version,
                   version.status, version.name, version.role_summary,
                   version.role_instruction, version.greeting, version.scene_code,
                   version.billing_rule_key,
                   billing.display_name AS billing_rule_name,
                   version.avatar_url,
                   version.avatar_resource_version, item.sort_order,
                   (SELECT COUNT(*) FROM official_assistant_builtin_skills skill
                    WHERE skill.assistant_version_id = version.id) AS built_in_skill_count,
                   version.published_at, version.disabled_at, version.created_by,
                   version.version, version.created_at, version.updated_at
            FROM official_assistant_manifests manifest
            INNER JOIN official_assistant_manifest_items item ON item.manifest_id = manifest.id
            INNER JOIN official_assistant_versions version ON version.id = item.assistant_version_id
            INNER JOIN official_assistants assistant ON assistant.id = version.assistant_id
            LEFT JOIN point_billing_rules billing
                ON billing.rule_key = version.billing_rule_key
               AND billing.status = 'ACTIVE'
            WHERE manifest.status = 'ACTIVE'
            ORDER BY item.sort_order, item.id
            """)
    List<OfficialAssistantRecord> findActiveCatalogItems();
}
