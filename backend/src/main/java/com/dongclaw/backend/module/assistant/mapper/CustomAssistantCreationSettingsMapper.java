package com.dongclaw.backend.module.assistant.mapper;

import com.dongclaw.backend.module.assistant.model.custom.settings.CustomAssistantCreationSettingsRecord;
import com.dongclaw.backend.module.assistant.model.custom.settings.CustomAssistantCreationSettingsUpdate;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface CustomAssistantCreationSettingsMapper {

    @Select("""
            SELECT settings.scene_route_id, route.public_id AS scene_route_public_id,
                   route.scene_code, settings.billing_rule_id,
                   billing.public_id AS billing_rule_public_id,
                   billing.rule_key AS billing_rule_key,
                   settings.runtime_scene_route_id,
                   runtime_route.public_id AS runtime_scene_route_public_id,
                   runtime_route.scene_code AS runtime_scene_code,
                   settings.runtime_billing_rule_id,
                   runtime_billing.public_id AS runtime_billing_rule_public_id,
                   runtime_billing.rule_key AS runtime_billing_rule_key,
                   settings.maximum_turns,
                   settings.maximum_output_units, settings.request_timeout_seconds,
                   settings.estimated_points, settings.avatar_free_regenerations,
                   settings.version, settings.created_at, settings.updated_at
            FROM custom_assistant_creation_settings settings
            INNER JOIN ai_scene_routes route ON route.id = settings.scene_route_id
            INNER JOIN point_billing_rules billing ON billing.id = settings.billing_rule_id
            INNER JOIN ai_scene_routes runtime_route
                ON runtime_route.id = settings.runtime_scene_route_id
            INNER JOIN point_billing_rules runtime_billing
                ON runtime_billing.id = settings.runtime_billing_rule_id
            WHERE settings.singleton_key = 1
            """)
    CustomAssistantCreationSettingsRecord find();

    @Insert("""
            INSERT INTO custom_assistant_creation_settings (
                singleton_key, scene_route_id, billing_rule_id,
                runtime_scene_route_id, runtime_billing_rule_id, maximum_turns,
                maximum_output_units, request_timeout_seconds, estimated_points,
                avatar_free_regenerations, updated_by, version
            ) VALUES (
                1, #{sceneRouteId}, #{billingRuleId},
                #{runtimeSceneRouteId}, #{runtimeBillingRuleId}, #{maximumTurns},
                #{maximumOutputUnits}, #{requestTimeoutSeconds}, #{estimatedPoints},
                #{avatarFreeRegenerations}, #{updatedBy}, 0
            )
            """)
    int insert(CustomAssistantCreationSettingsUpdate update);

    @Update("""
            UPDATE custom_assistant_creation_settings
            SET scene_route_id = #{sceneRouteId}, billing_rule_id = #{billingRuleId},
                runtime_scene_route_id = #{runtimeSceneRouteId},
                runtime_billing_rule_id = #{runtimeBillingRuleId},
                maximum_turns = #{maximumTurns},
                maximum_output_units = #{maximumOutputUnits},
                request_timeout_seconds = #{requestTimeoutSeconds},
                estimated_points = #{estimatedPoints},
                avatar_free_regenerations = #{avatarFreeRegenerations},
                updated_by = #{updatedBy}, version = version + 1
            WHERE singleton_key = 1 AND version = #{version}
            """)
    int update(CustomAssistantCreationSettingsUpdate update);
}
