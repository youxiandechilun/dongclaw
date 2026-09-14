package com.dongclaw.backend.module.ai.mapper;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.module.ai.mapper.provider.AiModelSqlProvider;
import com.dongclaw.backend.module.ai.model.connection.AiConfigurationStatus;
import com.dongclaw.backend.module.ai.model.model.AiModelCreation;
import com.dongclaw.backend.module.ai.model.model.AiModelRecord;
import com.dongclaw.backend.module.ai.model.model.AiModelUpdate;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.SelectProvider;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface AiModelMapper {

    @Select("SELECT COUNT(*) FROM ai_models")
    long count();

    @SelectProvider(type = AiModelSqlProvider.class, method = "page")
    List<AiModelRecord> page(PageQuery query);

    @SelectProvider(type = AiModelSqlProvider.class, method = "findByPublicId")
    AiModelRecord findByPublicId(@Param("publicId") String publicId);

    @SelectProvider(type = AiModelSqlProvider.class, method = "findById")
    AiModelRecord findById(@Param("id") long id);

    @Select(AiModelSqlProvider.SELECT_FIELDS
            + " WHERE m.model_key = #{modelKey} AND m.status = 'ACTIVE'")
    AiModelRecord findActiveByKey(@Param("modelKey") String modelKey);

    @Select("""
            SELECT COALESCE(MAX(model_version), 0)
            FROM ai_models WHERE model_key = #{modelKey} FOR UPDATE
            """)
    long maxVersionForUpdate(@Param("modelKey") String modelKey);

    @Insert("""
            INSERT INTO ai_models (
                public_id, model_key, model_version, connection_version_id,
                display_name, provider_model_identifier, status, text_generation,
                image_understanding, image_generation, video_generation, tool_calling,
                maximum_input_units, maximum_output_units, created_by
            ) VALUES (
                #{publicId}, #{modelKey}, #{modelVersion}, #{connectionVersionId},
                #{displayName}, #{providerModelIdentifier}, #{status}, #{textGeneration},
                #{imageUnderstanding}, #{imageGeneration}, #{videoGeneration}, #{toolCalling},
                #{maximumInputUnits}, #{maximumOutputUnits}, #{createdBy}
            )
            """)
    int insert(AiModelCreation creation);

    @Update("""
            UPDATE ai_models
            SET connection_version_id = #{connectionVersionId}, display_name = #{displayName},
                provider_model_identifier = #{providerModelIdentifier},
                text_generation = #{textGeneration}, image_understanding = #{imageUnderstanding},
                image_generation = #{imageGeneration}, video_generation = #{videoGeneration},
                tool_calling = #{toolCalling}, maximum_input_units = #{maximumInputUnits},
                maximum_output_units = #{maximumOutputUnits}, last_validation_code = NULL,
                last_validation_message = NULL, last_validated_at = NULL,
                version = version + 1
            WHERE id = #{id} AND status = 'DRAFT' AND version = #{version}
            """)
    int updateDraft(AiModelUpdate update);

    @Update("""
            UPDATE ai_models SET status = #{targetStatus}, version = version + 1
            WHERE id = #{id} AND status = #{expectedStatus} AND version = #{version}
            """)
    int updateStatus(
            @Param("id") long id,
            @Param("expectedStatus") AiConfigurationStatus expectedStatus,
            @Param("targetStatus") AiConfigurationStatus targetStatus,
            @Param("version") long version);

    @Update("""
            UPDATE ai_models
            SET status = #{status}, last_validation_code = #{code},
                last_validation_message = #{message}, last_validated_at = #{validatedAt},
                version = version + 1
            WHERE id = #{id} AND status = 'VALIDATING'
            """)
    int completeValidation(
            @Param("id") long id,
            @Param("status") AiConfigurationStatus status,
            @Param("code") String code,
            @Param("message") String message,
            @Param("validatedAt") OffsetDateTime validatedAt);

    @Update("""
            UPDATE ai_models
            SET status = 'DISABLED', disabled_at = #{disabledAt}, version = version + 1
            WHERE model_key = #{modelKey} AND status = 'ACTIVE' AND id <> #{exceptId}
            """)
    int disableOtherActive(
            @Param("modelKey") String modelKey,
            @Param("exceptId") long exceptId,
            @Param("disabledAt") OffsetDateTime disabledAt);

    @Update("""
            UPDATE ai_models
            SET status = 'ACTIVE', enabled_at = #{enabledAt}, disabled_at = NULL,
                version = version + 1
            WHERE id = #{id} AND status = 'READY_TO_PUBLISH' AND version = #{version}
            """)
    int enable(
            @Param("id") long id,
            @Param("version") long version,
            @Param("enabledAt") OffsetDateTime enabledAt);

    @Update("""
            UPDATE ai_models
            SET status = 'DISABLED', disabled_at = #{disabledAt}, version = version + 1
            WHERE id = #{id} AND status = 'ACTIVE' AND version = #{version}
            """)
    int disable(
            @Param("id") long id,
            @Param("version") long version,
            @Param("disabledAt") OffsetDateTime disabledAt);

    @Select("""
            SELECT COUNT(*) FROM ai_scene_routes
            WHERE status = 'ACTIVE'
              AND (primary_model_id = #{modelId} OR fallback_model_id = #{modelId})
            """)
    long countActiveRouteDependencies(@Param("modelId") long modelId);
}
