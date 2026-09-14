package com.dongclaw.backend.module.assistant.mapper;

import com.dongclaw.backend.module.assistant.model.custom.CustomAssistantCommands;
import com.dongclaw.backend.module.assistant.model.custom.CustomAssistantRecords;
import com.dongclaw.backend.module.assistant.model.runtime.AssistantExecutionProfile;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface CustomAssistantRoleMapper {

    @Select("""
            SELECT role.id, role.public_id, role.assistant_id,
                   assistant.public_id AS assistant_public_id,
                   role.configuration_version, role.role_positioning,
                   role.tone_and_style, role.default_delivery_format,
                   role.workflow_preference, role.greeting, role.role_instruction,
                   role.last_updated_by, role.updated_at
            FROM custom_assistant_role_versions role
            INNER JOIN custom_assistants assistant ON assistant.id = role.assistant_id
            WHERE assistant.user_id = #{userId}
              AND assistant.public_id = #{assistantPublicId}
              AND assistant.status = 'ACTIVE' AND role.status = 'ACTIVE'
            """)
    CustomAssistantRecords.RoleVersion findActiveOwned(
            @Param("userId") long userId,
            @Param("assistantPublicId") String assistantPublicId);

    @Select("""
            SELECT 'CUSTOM' AS assistant_kind, NULL AS official_assistant_id,
                   assistant.id AS custom_assistant_id, role.id AS role_version_id,
                   'CUSTOM' AS assistant_code,
                   assistant.public_id AS assistant_public_id,
                   assistant.name AS assistant_name,
                   CONCAT('/api/public/v1/avatar-resources/', avatar.public_id,
                          '/content?v=', avatar.resource_version) AS assistant_avatar_url,
                   role.greeting, role.role_instruction,
                   assistant.runtime_scene_code AS scene_code,
                   assistant.runtime_billing_rule_key AS billing_rule_key
            FROM custom_assistants assistant
            INNER JOIN custom_assistant_role_versions role
                ON role.assistant_id = assistant.id AND role.status = 'ACTIVE'
            INNER JOIN avatar_resources avatar ON avatar.id = assistant.avatar_resource_id
            WHERE assistant.user_id = #{userId}
              AND assistant.public_id = #{assistantPublicId}
              AND assistant.status = 'ACTIVE'
            """)
    AssistantExecutionProfile findActiveExecutionOwned(
            @Param("userId") long userId,
            @Param("assistantPublicId") String assistantPublicId);

    @Insert("""
            INSERT INTO custom_assistant_role_versions (
                public_id, assistant_id, configuration_version, status,
                role_positioning, tone_and_style, default_delivery_format,
                workflow_preference, greeting, role_instruction, last_updated_by
            ) VALUES (
                #{publicId}, #{assistantId}, #{configurationVersion}, 'ACTIVE',
                #{rolePositioning}, #{toneAndStyle}, #{defaultDeliveryFormat},
                #{workflowPreference}, #{greeting}, #{roleInstruction}, #{lastUpdatedBy}
            )
            """)
    int insertVersion(CustomAssistantCommands.CreateRoleVersion creation);

    @Select("""
            SELECT id FROM custom_assistant_role_versions
            WHERE public_id = #{publicId}
            """)
    Long findVersionId(@Param("publicId") String publicId);

    @Update("""
            UPDATE custom_assistant_role_versions
            SET status = 'HISTORICAL'
            WHERE id = #{id} AND status = 'ACTIVE'
            """)
    int archive(@Param("id") long id);

    @Select("""
            SELECT item_type, sort_order, item_text
            FROM custom_assistant_role_items
            WHERE role_version_id = #{roleVersionId}
            ORDER BY item_type, sort_order
            """)
    List<CustomAssistantRecords.RoleItem> listItems(
            @Param("roleVersionId") long roleVersionId);

    @Insert("""
            INSERT INTO custom_assistant_role_items (
                role_version_id, item_type, sort_order, item_text
            ) VALUES (
                #{roleVersionId}, #{itemType}, #{sortOrder}, #{itemText}
            )
            """)
    int insertItem(CustomAssistantCommands.CreateRoleItem creation);

    @Select("""
            SELECT public_id, user_message, assistant_reply, sort_order
            FROM custom_assistant_role_examples
            WHERE role_version_id = #{roleVersionId}
            ORDER BY sort_order, id
            """)
    List<CustomAssistantRecords.RoleExample> listExamples(
            @Param("roleVersionId") long roleVersionId);

    @Insert("""
            INSERT INTO custom_assistant_role_examples (
                public_id, role_version_id, user_message, assistant_reply, sort_order
            ) VALUES (
                #{publicId}, #{roleVersionId}, #{userMessage}, #{assistantReply}, #{sortOrder}
            )
            """)
    int insertExample(CustomAssistantCommands.CreateRoleExample creation);
}
