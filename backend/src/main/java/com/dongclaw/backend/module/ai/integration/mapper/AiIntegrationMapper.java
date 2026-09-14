package com.dongclaw.backend.module.ai.integration.mapper;

import com.dongclaw.backend.module.ai.integration.model.AiIntegrationSummaryRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface AiIntegrationMapper {

    String SUMMARY_FIELDS = """
            SELECT c.public_id AS integration_id, v.public_id AS configuration_id,
                   c.connection_key, c.display_name, v.status, v.protocol, v.base_uri,
                   (SELECT COUNT(*) FROM ai_models m
                    WHERE m.connection_version_id = v.id AND m.status = 'ACTIVE') AS model_count,
                   (SELECT COUNT(*) FROM ai_scene_routes r
                    WHERE r.status = 'ACTIVE' AND (
                        r.primary_model_id IN (SELECT id FROM ai_models WHERE connection_version_id = v.id)
                        OR r.fallback_model_id IN (SELECT id FROM ai_models WHERE connection_version_id = v.id)
                    )) AS route_count,
                   (SELECT COUNT(*) FROM ai_model_price_versions p
                    INNER JOIN ai_models pm ON pm.id = p.model_id
                    WHERE pm.connection_version_id = v.id AND p.status = 'ACTIVE') AS priced_model_count,
                   (SELECT COUNT(*) FROM point_billing_rules b
                    WHERE b.status = 'ACTIVE') AS billing_rule_count,
                   v.last_validated_at, v.updated_at
            FROM ai_service_connections c
            INNER JOIN ai_service_connection_versions v ON v.connection_id = c.id
            WHERE v.configuration_version = (
                SELECT MAX(latest.configuration_version)
                FROM ai_service_connection_versions latest
                WHERE latest.connection_id = c.id
            )
            """;

    @Select(SUMMARY_FIELDS + " ORDER BY v.updated_at DESC")
    List<AiIntegrationSummaryRecord> listSummaries();

    @Select(SUMMARY_FIELDS + " AND c.public_id = #{integrationId}")
    AiIntegrationSummaryRecord findSummary(@Param("integrationId") String integrationId);

    @Select("""
            SELECT provider_model_identifier
            FROM ai_models
            WHERE connection_version_id = (
                SELECT id FROM ai_service_connection_versions
                WHERE public_id = #{configurationId}
            ) AND status <> 'DISABLED'
            """)
    List<String> listModelIdentifiers(@Param("configurationId") String configurationId);
}
