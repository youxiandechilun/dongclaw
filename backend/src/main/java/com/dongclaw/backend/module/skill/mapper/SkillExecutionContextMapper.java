package com.dongclaw.backend.module.skill.mapper;

import com.dongclaw.backend.module.skill.model.command.SkillExecutionContextCreation;
import com.dongclaw.backend.module.skill.model.runtime.SkillExecutionRecords;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface SkillExecutionContextMapper {

    @Select("""
            SELECT installation.id AS installation_id,
                   version.id AS skill_version_id,
                   skill.name AS skill_name, version.semantic_version,
                   version.package_content
            FROM skill_installations installation
            INNER JOIN skills skill ON skill.id = installation.skill_id
            INNER JOIN skill_versions version
                ON version.id = installation.skill_version_id
               AND version.signature_verified = TRUE
            LEFT JOIN custom_assistants custom
                ON custom.id = installation.custom_assistant_id
            LEFT JOIN official_assistants official
                ON official.id = installation.official_assistant_id
            WHERE installation.user_id = #{userId}
              AND installation.assistant_type = #{assistantType}
              AND installation.status = 'ACTIVE' AND installation.enabled = TRUE
              AND CASE installation.assistant_type
                    WHEN 'OFFICIAL' THEN official.public_id
                    ELSE custom.public_id
                  END = #{assistantPublicId}
            ORDER BY skill.name, installation.id
            """)
    List<SkillExecutionRecords.Package> listEnabledPackages(
            @Param("userId") long userId,
            @Param("assistantType") String assistantType,
            @Param("assistantPublicId") String assistantPublicId);

    @Insert("""
            INSERT INTO ai_task_skill_contexts (
                task_id, installation_id, skill_version_id, skill_name,
                semantic_version, instruction, instruction_sha256, sort_order
            ) VALUES (
                #{taskId}, #{installationId}, #{skillVersionId}, #{skillName},
                #{semanticVersion}, #{instruction}, #{instructionSha256}, #{sortOrder}
            )
            """)
    int insert(SkillExecutionContextCreation creation);

    @Insert("""
            INSERT INTO ai_task_skill_contexts (
                task_id, installation_id, skill_version_id, skill_name,
                semantic_version, instruction, instruction_sha256, sort_order
            )
            SELECT #{targetTaskId}, installation_id, skill_version_id, skill_name,
                   semantic_version, instruction, instruction_sha256, sort_order
            FROM ai_task_skill_contexts
            WHERE task_id = #{sourceTaskId}
            ORDER BY sort_order, id
            """)
    int copyTaskContexts(
            @Param("sourceTaskId") long sourceTaskId,
            @Param("targetTaskId") long targetTaskId);

    @Select("""
            SELECT skill_name, semantic_version, instruction
            FROM ai_task_skill_contexts
            WHERE task_id = #{taskId}
            ORDER BY sort_order, id
            """)
    List<SkillExecutionRecords.Instruction> listTaskInstructions(
            @Param("taskId") long taskId);
}
