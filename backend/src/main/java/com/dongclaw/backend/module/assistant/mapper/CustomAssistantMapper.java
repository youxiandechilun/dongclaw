package com.dongclaw.backend.module.assistant.mapper;

import com.dongclaw.backend.module.assistant.mapper.provider.CustomAssistantSqlProvider;
import com.dongclaw.backend.module.assistant.model.custom.CustomAssistantCommands;
import com.dongclaw.backend.module.assistant.model.custom.CustomAssistantRecords;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.SelectProvider;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface CustomAssistantMapper {

    @Select("SELECT id FROM users WHERE id = #{userId} FOR UPDATE")
    Long lockUser(@Param("userId") long userId);

    @SelectProvider(type = CustomAssistantSqlProvider.class, method = "listByUser")
    List<CustomAssistantRecords.Assistant> listByUser(@Param("userId") long userId);

    @SelectProvider(type = CustomAssistantSqlProvider.class, method = "findOwned")
    CustomAssistantRecords.Assistant findOwned(
            @Param("userId") long userId,
            @Param("publicId") String publicId);

    @SelectProvider(type = CustomAssistantSqlProvider.class, method = "findOwnedForUpdate")
    CustomAssistantRecords.Assistant findOwnedForUpdate(
            @Param("userId") long userId,
            @Param("publicId") String publicId);

    @Select("""
            SELECT COUNT(*) FROM official_assistant_versions
            WHERE status = 'ACTIVE' AND LOWER(name) = #{normalizedName}
            """)
    long countActiveOfficialName(@Param("normalizedName") String normalizedName);

    @Select("""
            SELECT COUNT(*) FROM custom_assistants
            WHERE user_id = #{userId} AND status = 'ACTIVE'
              AND normalized_name = #{normalizedName}
            """)
    long countOwnedName(
            @Param("userId") long userId,
            @Param("normalizedName") String normalizedName);

    @Insert("""
            INSERT INTO custom_assistants (
                public_id, user_id, wizard_session_id, name,
                normalized_name, avatar_resource_id,
                runtime_scene_code, runtime_billing_rule_key
            ) VALUES (
                #{publicId}, #{userId}, #{wizardSessionId}, #{name},
                #{normalizedName}, #{avatarResourceId},
                #{runtimeSceneCode}, #{runtimeBillingRuleKey}
            )
            """)
    int insert(CustomAssistantCommands.CreateAssistant creation);

    @Select("SELECT id FROM custom_assistants WHERE public_id = #{publicId}")
    Long findId(@Param("publicId") String publicId);

    @Update("""
            UPDATE custom_assistants
            SET status = 'DELETED', deleted_at = #{deletedAt}, version = version + 1
            WHERE id = #{id} AND user_id = #{userId}
              AND status = 'ACTIVE' AND version = #{version}
            """)
    int softDelete(
            @Param("id") long id,
            @Param("userId") long userId,
            @Param("version") long version,
            @Param("deletedAt") OffsetDateTime deletedAt);

    @Select("""
            SELECT request.assistant_id, assistant.public_id AS assistant_public_id,
                   request.request_fingerprint
            FROM custom_assistant_creation_requests request
            INNER JOIN custom_assistants assistant ON assistant.id = request.assistant_id
            WHERE request.user_id = #{userId}
              AND request.idempotency_key_hash = #{keyHash}
            """)
    CustomAssistantRecords.CreationReplay findCreationReplay(
            @Param("userId") long userId,
            @Param("keyHash") String keyHash);

    @Insert("""
            INSERT INTO custom_assistant_creation_requests (
                user_id, idempotency_key_hash, request_fingerprint, assistant_id
            ) VALUES (
                #{userId}, #{idempotencyKeyHash}, #{requestFingerprint}, #{assistantId}
            )
            """)
    int insertCreationRequest(CustomAssistantCommands.CreateRequest creation);
}
