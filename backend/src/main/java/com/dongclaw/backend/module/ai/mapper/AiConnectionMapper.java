package com.dongclaw.backend.module.ai.mapper;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.module.ai.mapper.provider.AiConnectionSqlProvider;
import com.dongclaw.backend.module.ai.model.connection.AiConfigurationStatus;
import com.dongclaw.backend.module.ai.model.connection.AiConnectionCreation;
import com.dongclaw.backend.module.ai.model.connection.AiConnectionRecord;
import com.dongclaw.backend.module.ai.model.connection.AiConnectionUpdate;
import com.dongclaw.backend.module.ai.model.connection.AiConnectionVersionCreation;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.SelectProvider;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface AiConnectionMapper {

    @Select("SELECT COUNT(*) FROM ai_service_connection_versions")
    long count();

    @SelectProvider(type = AiConnectionSqlProvider.class, method = "page")
    List<AiConnectionRecord> page(PageQuery query);

    @SelectProvider(type = AiConnectionSqlProvider.class, method = "findByPublicId")
    AiConnectionRecord findByPublicId(@Param("publicId") String publicId);

    @SelectProvider(type = AiConnectionSqlProvider.class, method = "findById")
    AiConnectionRecord findById(@Param("id") long id);

    @SelectProvider(type = AiConnectionSqlProvider.class, method = "findActiveByConnectionId")
    AiConnectionRecord findActiveByConnectionId(@Param("connectionId") long connectionId);

    @Select("""
            SELECT id FROM ai_service_connections WHERE connection_key = #{connectionKey}
            """)
    Long findConnectionIdByKey(@Param("connectionKey") String connectionKey);

    @Insert("""
            INSERT INTO ai_service_connections (public_id, connection_key, display_name, created_by)
            VALUES (#{publicId}, #{connectionKey}, #{displayName}, #{createdBy})
            """)
    int insertConnection(AiConnectionCreation creation);

    @Select("""
            SELECT id FROM ai_service_connections WHERE public_id = #{publicId}
            """)
    Long findConnectionIdByPublicId(@Param("publicId") String publicId);

    @Select("""
            SELECT COALESCE(MAX(configuration_version), 0)
            FROM ai_service_connection_versions
            WHERE connection_id = #{connectionId}
            FOR UPDATE
            """)
    long maxVersionForUpdate(@Param("connectionId") long connectionId);

    @Insert("""
            INSERT INTO ai_service_connection_versions (
                public_id, connection_id, configuration_version, status, protocol,
                base_uri, api_key_credential_public_id, validation_model_identifier,
                request_timeout_ms, maximum_concurrency, warning_balance_minor,
                currency, created_by
            ) VALUES (
                #{publicId}, #{connectionId}, #{configurationVersion}, #{status}, #{protocol},
                #{baseUri}, #{apiKeyCredentialPublicId}, #{validationModelIdentifier},
                #{requestTimeoutMs}, #{maximumConcurrency}, #{warningBalanceMinor},
                #{currency}, #{createdBy}
            )
            """)
    int insertVersion(AiConnectionVersionCreation creation);

    @Update("""
            UPDATE ai_service_connections SET display_name = #{displayName}
            WHERE id = #{connectionId}
            """)
    int updateDisplayName(
            @Param("connectionId") long connectionId,
            @Param("displayName") String displayName);

    @Update("""
            UPDATE ai_service_connection_versions
            SET protocol = #{protocol}, base_uri = #{baseUri},
                api_key_credential_public_id = #{apiKeyCredentialPublicId},
                validation_model_identifier = #{validationModelIdentifier},
                request_timeout_ms = #{requestTimeoutMs},
                maximum_concurrency = #{maximumConcurrency},
                warning_balance_minor = #{warningBalanceMinor}, currency = #{currency},
                last_validation_code = NULL, last_validation_message = NULL,
                last_validated_at = NULL, version = version + 1
            WHERE id = #{id} AND status = 'DRAFT' AND version = #{version}
            """)
    int updateDraft(AiConnectionUpdate update);

    @Update("""
            UPDATE ai_service_connection_versions
            SET status = #{targetStatus}, version = version + 1
            WHERE id = #{id} AND status = #{expectedStatus} AND version = #{version}
            """)
    int updateStatus(
            @Param("id") long id,
            @Param("expectedStatus") AiConfigurationStatus expectedStatus,
            @Param("targetStatus") AiConfigurationStatus targetStatus,
            @Param("version") long version);

    @Update("""
            UPDATE ai_service_connection_versions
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
            UPDATE ai_service_connection_versions
            SET status = 'DISABLED', disabled_at = #{disabledAt}, version = version + 1
            WHERE connection_id = #{connectionId} AND status = 'ACTIVE' AND id <> #{exceptId}
            """)
    int disableOtherActive(
            @Param("connectionId") long connectionId,
            @Param("exceptId") long exceptId,
            @Param("disabledAt") OffsetDateTime disabledAt);

    @Update("""
            UPDATE ai_service_connection_versions
            SET status = 'ACTIVE', published_at = #{publishedAt}, disabled_at = NULL,
                version = version + 1
            WHERE id = #{id} AND status = 'READY_TO_PUBLISH' AND version = #{version}
            """)
    int publish(
            @Param("id") long id,
            @Param("version") long version,
            @Param("publishedAt") OffsetDateTime publishedAt);

    @Update("""
            UPDATE ai_service_connection_versions
            SET status = 'DISABLED', disabled_at = #{disabledAt}, version = version + 1
            WHERE id = #{id} AND status = 'ACTIVE' AND version = #{version}
            """)
    int disable(
            @Param("id") long id,
            @Param("version") long version,
            @Param("disabledAt") OffsetDateTime disabledAt);

    @Select("""
            SELECT COUNT(*)
            FROM ai_scene_routes r
            INNER JOIN ai_models primary_model ON primary_model.id = r.primary_model_id
            LEFT JOIN ai_models fallback_model ON fallback_model.id = r.fallback_model_id
            INNER JOIN ai_service_connection_versions primary_connection
                ON primary_connection.id = primary_model.connection_version_id
            LEFT JOIN ai_service_connection_versions fallback_connection
                ON fallback_connection.id = fallback_model.connection_version_id
            WHERE r.status = 'ACTIVE'
              AND (primary_connection.connection_id = #{connectionId}
                   OR fallback_connection.connection_id = #{connectionId})
            """)
    long countActiveRouteDependencies(@Param("connectionId") long connectionId);
}
