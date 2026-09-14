package com.dongclaw.backend.module.assistant.mapper;

import com.dongclaw.backend.module.assistant.model.official.skill.OfficialAssistantSkillCreation;
import com.dongclaw.backend.module.assistant.model.official.skill.OfficialAssistantSkillRecord;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface OfficialAssistantSkillMapper {

    @Insert("""
            INSERT INTO official_assistant_builtin_skills (
                assistant_version_id, skill_order, name, description,
                instruction, source_sha256
            ) VALUES (
                #{assistantVersionId}, #{skillOrder}, #{name}, #{description},
                #{instruction}, #{sourceSha256}
            )
            """)
    int insert(OfficialAssistantSkillCreation creation);

    @Select("""
            SELECT skill_order, name, description, instruction, source_sha256
            FROM official_assistant_builtin_skills
            WHERE assistant_version_id = #{assistantVersionId}
            ORDER BY skill_order ASC, id ASC
            """)
    java.util.List<OfficialAssistantSkillRecord> listByVersionId(
            @Param("assistantVersionId") long assistantVersionId);

    @Insert("""
            INSERT INTO official_assistant_builtin_skills (
                assistant_version_id, skill_order, name, description,
                instruction, source_sha256
            )
            SELECT #{targetVersionId}, skill_order, name, description,
                   instruction, source_sha256
            FROM official_assistant_builtin_skills
            WHERE assistant_version_id = #{sourceVersionId}
            ORDER BY skill_order ASC, id ASC
            """)
    int copyAll(
            @Param("sourceVersionId") long sourceVersionId,
            @Param("targetVersionId") long targetVersionId);

    @Delete("""
            DELETE FROM official_assistant_builtin_skills
            WHERE assistant_version_id = #{assistantVersionId}
            """)
    int deleteAll(@Param("assistantVersionId") long assistantVersionId);
}
