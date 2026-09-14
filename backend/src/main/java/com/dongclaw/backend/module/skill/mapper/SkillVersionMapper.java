package com.dongclaw.backend.module.skill.mapper;

import com.dongclaw.backend.module.skill.model.command.SkillCommands;
import com.dongclaw.backend.module.skill.model.record.SkillRecords;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface SkillVersionMapper {

    String VERSION_FIELDS = """
            SELECT v.id, v.public_id, v.skill_id,
                   s.public_id AS skill_public_id, s.name AS skill_name,
                   v.semantic_version, v.status, v.minimum_client_version,
                   v.package_media_type, v.package_size_bytes, v.package_sha256,
                   v.package_content, v.signature_algorithm, v.signing_public_key,
                   v.signing_key_fingerprint, v.signature_value, v.signature_verified,
                   v.security_note, v.accesses_network, v.executes_local_code,
                   v.uses_high_cost_model, v.requires_points,
                   v.minimum_estimated_points, v.maximum_estimated_points,
                   v.changelog_note, v.released_at, v.revoked_at, v.version,
                   v.created_at, v.updated_at
            FROM skill_versions v
            INNER JOIN skills s ON s.id = v.skill_id
            """;

    @Insert("""
            INSERT INTO skill_versions (
                public_id, skill_id, semantic_version, minimum_client_version,
                package_media_type, package_size_bytes, package_sha256, package_content,
                signature_algorithm, signing_public_key, signing_key_fingerprint,
                signature_value, signature_verified, security_note,
                accesses_network, executes_local_code, uses_high_cost_model,
                requires_points, minimum_estimated_points, maximum_estimated_points,
                changelog_note, created_by
            ) VALUES (
                #{publicId}, #{skillId}, #{semanticVersion}, #{minimumClientVersion},
                #{packageMediaType}, #{packageSizeBytes}, #{packageSha256}, #{packageContent},
                #{signatureAlgorithm}, #{signingPublicKey}, #{signingKeyFingerprint},
                #{signatureValue}, TRUE, #{securityNote},
                #{accessesNetwork}, #{executesLocalCode}, #{usesHighCostModel},
                #{requiresPoints}, #{minimumEstimatedPoints}, #{maximumEstimatedPoints},
                #{changelogNote}, #{createdBy}
            )
            """)
    int insert(SkillCommands.CreateVersion creation);

    @Select("""
            SELECT COUNT(*) FROM skill_versions
            WHERE skill_id = #{skillId} AND semantic_version = #{semanticVersion}
            """)
    long countSemanticVersion(
            @Param("skillId") long skillId,
            @Param("semanticVersion") String semanticVersion);

    @Select("SELECT id FROM skill_versions WHERE public_id = #{publicId}")
    Long findId(@Param("publicId") String publicId);

    @Select(VERSION_FIELDS + " WHERE v.public_id = #{publicId}")
    SkillRecords.Version findByPublicId(@Param("publicId") String publicId);

    @Select(VERSION_FIELDS + " WHERE v.public_id = #{versionId} AND s.public_id = #{skillId}")
    SkillRecords.Version findOwned(
            @Param("skillId") String skillId,
            @Param("versionId") String versionId);

    @Select(VERSION_FIELDS + " WHERE v.skill_id = #{skillId} ORDER BY v.created_at DESC, v.id DESC")
    List<SkillRecords.Version> listBySkill(@Param("skillId") long skillId);

    @Select(VERSION_FIELDS + " WHERE v.id = #{id}")
    SkillRecords.Version findById(@Param("id") long id);

    @Update("""
            UPDATE skill_versions
            SET status = 'PUBLISHED', released_at = #{now}, version = version + 1
            WHERE id = #{id} AND status = 'READY_TO_PUBLISH'
              AND signature_verified = TRUE AND version = #{version}
            """)
    int publish(
            @Param("id") long id,
            @Param("version") long version,
            @Param("now") OffsetDateTime now);

    @Insert("""
            INSERT INTO skill_version_items (
                skill_version_id, item_type, item_value, sort_order
            ) VALUES (#{skillVersionId}, #{itemType}, #{itemValue}, #{sortOrder})
            """)
    int insertItem(SkillCommands.CreateItem creation);

    @Insert("""
            INSERT INTO skill_version_examples (
                skill_version_id, title, body, sort_order
            ) VALUES (#{skillVersionId}, #{title}, #{body}, #{sortOrder})
            """)
    int insertExample(SkillCommands.CreateExample creation);

    @Insert("""
            INSERT INTO skill_version_permissions (
                skill_version_id, permission_key, label, explanation, sort_order
            ) VALUES (
                #{skillVersionId}, #{permissionKey}, #{label}, #{explanation}, #{sortOrder}
            )
            """)
    int insertPermission(SkillCommands.CreatePermission creation);

    @Insert("""
            INSERT INTO skill_version_relations (
                skill_version_id, relation_type, related_skill_id
            ) VALUES (#{skillVersionId}, #{relationType}, #{relatedSkillId})
            """)
    int insertRelation(SkillCommands.CreateRelation creation);

    @Select("""
            SELECT item_type, item_value, sort_order
            FROM skill_version_items WHERE skill_version_id = #{versionId}
            ORDER BY item_type, sort_order
            """)
    List<SkillRecords.Item> listItems(@Param("versionId") long versionId);

    @Select("""
            SELECT title, body, sort_order
            FROM skill_version_examples WHERE skill_version_id = #{versionId}
            ORDER BY sort_order, id
            """)
    List<SkillRecords.Example> listExamples(@Param("versionId") long versionId);

    @Select("""
            SELECT permission_key, label, explanation, sort_order
            FROM skill_version_permissions WHERE skill_version_id = #{versionId}
            ORDER BY sort_order, id
            """)
    List<SkillRecords.Permission> listPermissions(@Param("versionId") long versionId);

    @Select("""
            SELECT r.relation_type, r.related_skill_id,
                   s.public_id AS related_skill_public_id, s.name AS related_skill_name
            FROM skill_version_relations r
            INNER JOIN skills s ON s.id = r.related_skill_id
            WHERE r.skill_version_id = #{versionId}
            ORDER BY r.relation_type, s.name, s.id
            """)
    List<SkillRecords.Relation> listRelations(@Param("versionId") long versionId);

    @Select("""
            SELECT semantic_version, changelog_note, released_at
            FROM skill_versions
            WHERE skill_id = #{skillId} AND status = 'PUBLISHED'
            ORDER BY released_at DESC, id DESC
            """)
    List<SkillRecords.Changelog> listChangelog(@Param("skillId") long skillId);
}
