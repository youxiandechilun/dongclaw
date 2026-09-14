package com.dongclaw.backend.module.assistant.mapper;

import com.dongclaw.backend.module.assistant.model.custom.AssistantWizardCommands;
import com.dongclaw.backend.module.assistant.model.custom.AssistantWizardSessionRecord;
import com.dongclaw.backend.module.assistant.model.custom.wizard.AssistantWizardRecords;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface AssistantWizardMapper {

    @Insert("""
            INSERT INTO assistant_wizard_sessions (
                public_id, user_id, estimated_points, settings_version,
                scene_route_id, billing_rule_id, maximum_turns,
                maximum_output_units, request_timeout_seconds,
                runtime_scene_code, runtime_billing_rule_key, expires_at
            ) VALUES (
                #{publicId}, #{userId}, #{estimatedPoints}, #{settingsVersion},
                #{sceneRouteId}, #{billingRuleId}, #{maximumTurns},
                #{maximumOutputUnits}, #{requestTimeoutSeconds},
                #{runtimeSceneCode}, #{runtimeBillingRuleKey}, #{expiresAt}
            )
            """)
    int insert(AssistantWizardCommands.CreateSession creation);

    @Select("""
            SELECT id, public_id, user_id, step, status, draft_name,
                   draft_role_instruction, draft_greeting, role_positioning, tone_and_style,
                   default_delivery_format, workflow_preference,
                   estimated_points, settings_version, scene_route_id,
                   billing_rule_id, maximum_turns, maximum_output_units,
                   request_timeout_seconds, runtime_scene_code,
                   runtime_billing_rule_key, user_turn_count, completed_at, expires_at,
                   version, created_at, updated_at
            FROM assistant_wizard_sessions
            WHERE user_id = #{userId} AND public_id = #{publicId}
            FOR UPDATE
            """)
    AssistantWizardSessionRecord findOwnedForUpdate(
            @Param("userId") long userId,
            @Param("publicId") String publicId);

    @Select("""
            SELECT id, public_id, user_id, step, status, draft_name,
                   draft_role_instruction, draft_greeting, role_positioning, tone_and_style,
                   default_delivery_format, workflow_preference,
                   estimated_points, settings_version, scene_route_id,
                   billing_rule_id, maximum_turns, maximum_output_units,
                   request_timeout_seconds, runtime_scene_code,
                   runtime_billing_rule_key, user_turn_count, completed_at, expires_at,
                   version, created_at, updated_at
            FROM assistant_wizard_sessions
            WHERE user_id = #{userId} AND public_id = #{publicId}
            """)
    AssistantWizardSessionRecord findOwned(
            @Param("userId") long userId,
            @Param("publicId") String publicId);

    @Select("""
            SELECT id, public_id, user_id, step, status, draft_name,
                   draft_role_instruction, draft_greeting, role_positioning, tone_and_style,
                   default_delivery_format, workflow_preference,
                   estimated_points, settings_version, scene_route_id,
                   billing_rule_id, maximum_turns, maximum_output_units,
                   request_timeout_seconds, runtime_scene_code,
                   runtime_billing_rule_key, user_turn_count, completed_at, expires_at,
                   version, created_at, updated_at
            FROM assistant_wizard_sessions
            WHERE user_id = #{userId} AND status IN ('ACTIVE', 'PROCESSING')
              AND expires_at > #{now}
            ORDER BY updated_at DESC, id DESC LIMIT 1 FOR UPDATE
            """)
    AssistantWizardSessionRecord findLatestOpenForUpdate(
            @Param("userId") long userId,
            @Param("now") OffsetDateTime now);

    @Select("""
            SELECT id, public_id, user_id, step, status, draft_name,
                   draft_role_instruction, draft_greeting, role_positioning, tone_and_style,
                   default_delivery_format, workflow_preference,
                   estimated_points, settings_version, scene_route_id,
                   billing_rule_id, maximum_turns, maximum_output_units,
                   request_timeout_seconds, runtime_scene_code,
                   runtime_billing_rule_key, user_turn_count, completed_at, expires_at,
                   version, created_at, updated_at
            FROM assistant_wizard_sessions
            WHERE status IN ('ACTIVE', 'PROCESSING') AND expires_at <= #{now}
            ORDER BY expires_at, id LIMIT #{limit} FOR UPDATE SKIP LOCKED
            """)
    List<AssistantWizardSessionRecord> listExpiredForUpdate(
            @Param("now") OffsetDateTime now,
            @Param("limit") int limit);

    @Update("""
            UPDATE assistant_wizard_sessions
            SET status = 'EXPIRED', version = version + 1
            WHERE id = #{id} AND status IN ('ACTIVE', 'PROCESSING')
              AND version = #{version}
            """)
    int markExpired(@Param("id") long id, @Param("version") long version);

    @Select("""
            SELECT id, public_id, role, content, created_at
            FROM assistant_wizard_turns
            WHERE wizard_session_id = #{sessionId}
            ORDER BY created_at, id
            """)
    List<AssistantWizardRecords.Turn> listTurns(@Param("sessionId") long sessionId);

    @Select("""
            SELECT reply.turn_id, reply.reply_text
            FROM assistant_wizard_suggested_replies reply
            INNER JOIN assistant_wizard_turns turn ON turn.id = reply.turn_id
            WHERE turn.wizard_session_id = #{sessionId}
            ORDER BY turn.created_at, turn.id, reply.sort_order
            """)
    List<AssistantWizardRecords.SuggestedReply> listSuggestedReplies(
            @Param("sessionId") long sessionId);

    @Select("""
            SELECT field_key AS `key`, label, field_value AS value, sort_order
            FROM assistant_wizard_confirmed_fields
            WHERE wizard_session_id = #{sessionId}
            ORDER BY sort_order, field_key
            """)
    List<AssistantWizardRecords.ConfirmedField> listConfirmedFields(
            @Param("sessionId") long sessionId);

    @Select("""
            SELECT item_type, sort_order, item_text
            FROM assistant_wizard_role_items
            WHERE wizard_session_id = #{sessionId}
            ORDER BY item_type, sort_order
            """)
    List<AssistantWizardRecords.RoleItem> listRoleItems(@Param("sessionId") long sessionId);

    @Select("""
            SELECT user_message, assistant_reply, sort_order
            FROM assistant_wizard_role_examples
            WHERE wizard_session_id = #{sessionId}
            ORDER BY sort_order, id
            """)
    List<AssistantWizardRecords.RoleExample> listRoleExamples(
            @Param("sessionId") long sessionId);

    @Update("""
            UPDATE assistant_wizard_sessions
            SET status = 'PROCESSING', version = version + 1
            WHERE id = #{id} AND status = 'ACTIVE' AND version = #{version}
              AND expires_at > #{now} AND user_turn_count < #{maximumTurns}
            """)
    int claimReply(
            @Param("id") long id,
            @Param("version") long version,
            @Param("maximumTurns") int maximumTurns,
            @Param("now") OffsetDateTime now);

    @Update("""
            UPDATE assistant_wizard_sessions
            SET status = 'ACTIVE', version = version + 1
            WHERE id = #{id} AND status = 'PROCESSING' AND version = #{version}
            """)
    int releaseReply(@Param("id") long id, @Param("version") long version);

    @Insert("""
            INSERT INTO assistant_wizard_turns (
                public_id, wizard_session_id, role, content
            ) VALUES (#{publicId}, #{wizardSessionId}, #{role}, #{content})
            """)
    int insertTurn(AssistantWizardCommands.CreateTurn turn);

    @Select("SELECT id FROM assistant_wizard_turns WHERE public_id = #{publicId}")
    Long findTurnId(@Param("publicId") String publicId);

    @Insert("""
            INSERT INTO assistant_wizard_suggested_replies (
                turn_id, sort_order, reply_text
            ) VALUES (#{turnId}, #{sortOrder}, #{replyText})
            """)
    int insertSuggestedReply(
            @Param("turnId") long turnId,
            @Param("sortOrder") int sortOrder,
            @Param("replyText") String replyText);

    @Insert("""
            INSERT INTO assistant_wizard_confirmed_fields (
                wizard_session_id, field_key, label, field_value, sort_order
            ) VALUES (#{wizardSessionId}, #{key}, #{label}, #{value}, #{sortOrder})
            ON DUPLICATE KEY UPDATE label = VALUES(label),
                field_value = VALUES(field_value), sort_order = VALUES(sort_order)
            """)
    int upsertConfirmedField(AssistantWizardCommands.ConfirmedField field);

    @Delete("DELETE FROM assistant_wizard_role_items WHERE wizard_session_id = #{sessionId}")
    int deleteRoleItems(@Param("sessionId") long sessionId);

    @Insert("""
            INSERT INTO assistant_wizard_role_items (
                wizard_session_id, item_type, sort_order, item_text
            ) VALUES (#{wizardSessionId}, #{itemType}, #{sortOrder}, #{itemText})
            """)
    int insertRoleItem(AssistantWizardCommands.RoleItem item);

    @Delete("DELETE FROM assistant_wizard_role_examples WHERE wizard_session_id = #{sessionId}")
    int deleteRoleExamples(@Param("sessionId") long sessionId);

    @Insert("""
            INSERT INTO assistant_wizard_role_examples (
                wizard_session_id, user_message, assistant_reply, sort_order
            ) VALUES (#{wizardSessionId}, #{userMessage}, #{assistantReply}, #{sortOrder})
            """)
    int insertRoleExample(AssistantWizardCommands.RoleExample example);

    @Update("""
            UPDATE assistant_wizard_sessions
            SET step = #{step}, status = 'ACTIVE',
                draft_role_instruction = #{draftRoleInstruction},
                draft_greeting = #{draftGreeting},
                role_positioning = #{rolePositioning},
                tone_and_style = #{toneAndStyle},
                default_delivery_format = #{defaultDeliveryFormat},
                workflow_preference = #{workflowPreference},
                user_turn_count = user_turn_count + 1, version = version + 1
            WHERE id = #{id} AND status = 'PROCESSING' AND version = #{version}
            """)
    int finishReply(AssistantWizardCommands.FinishReply finish);

    @Insert("""
            INSERT INTO assistant_wizard_ai_calls (
                public_id, wizard_session_id, attempt_number,
                connection_version_id, model_id, provider_request_id,
                input_units, output_units, latency_ms, succeeded,
                result_code, occurred_at
            ) VALUES (
                #{publicId}, #{wizardSessionId}, #{attemptNumber},
                #{connectionVersionId}, #{modelId}, #{providerRequestId},
                #{inputUnits}, #{outputUnits}, #{latencyMs}, #{succeeded},
                #{resultCode}, #{occurredAt}
            )
            """)
    int insertAiCall(AssistantWizardCommands.AiCall call);

    @Select("""
            SELECT SUM(input_units) AS input_units,
                   SUM(output_units) AS output_units,
                   SUM(CASE WHEN input_units IS NULL THEN 1 ELSE 0 END)
                       AS unknown_input_count,
                   SUM(CASE WHEN output_units IS NULL THEN 1 ELSE 0 END)
                       AS unknown_output_count
            FROM assistant_wizard_ai_calls
            WHERE wizard_session_id = #{sessionId} AND succeeded = TRUE
            """)
    AssistantWizardRecords.UsageTotals usageTotals(@Param("sessionId") long sessionId);

    @Update("""
            UPDATE assistant_wizard_sessions
            SET step = 'COMPLETED', status = 'COMPLETED',
                draft_name = #{draftName}, completed_at = #{completedAt},
                version = version + 1
            WHERE id = #{id} AND status = 'ACTIVE'
              AND step IN ('NAME', 'AVATAR', 'SUMMARY') AND version = #{version}
            """)
    int markCompleted(
            @Param("id") long id,
            @Param("version") long version,
            @Param("draftName") String draftName,
            @Param("completedAt") OffsetDateTime completedAt);

    @Update("""
            UPDATE assistant_wizard_sessions
            SET step = 'COMPLETED', status = 'COMPLETED',
                draft_name = #{draftName},
                draft_role_instruction = #{draftRoleInstruction},
                role_positioning = #{rolePositioning},
                tone_and_style = #{toneAndStyle},
                default_delivery_format = #{defaultDeliveryFormat},
                workflow_preference = #{workflowPreference},
                completed_at = #{completedAt}, version = version + 1
            WHERE id = #{id} AND status = 'ACTIVE' AND version = #{version}
            """)
    int complete(AssistantWizardCommands.CompleteSession completion);
}
