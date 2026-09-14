package com.dongclaw.backend.module.assistant.mapper;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.module.assistant.mapper.provider.OfficialAssistantSqlProvider;
import com.dongclaw.backend.module.assistant.model.official.OfficialAssistantCreation;
import com.dongclaw.backend.module.assistant.model.official.OfficialAssistantAvatarUpdate;
import com.dongclaw.backend.module.assistant.model.official.OfficialAssistantDraftUpdate;
import com.dongclaw.backend.module.assistant.model.official.OfficialAssistantOrderUpdate;
import com.dongclaw.backend.module.assistant.model.official.OfficialAssistantRecord;
import com.dongclaw.backend.module.assistant.model.official.OfficialAssistantVersionCreation;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.SelectProvider;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface OfficialAssistantMapper {

    @Select("SELECT COUNT(*) FROM official_assistants")
    long count();

    @Select("SELECT DISTINCT name FROM official_assistant_versions")
    List<String> listAllVersionNames();

    @SelectProvider(type = OfficialAssistantSqlProvider.class, method = "page")
    List<OfficialAssistantRecord> page(PageQuery query);

    @SelectProvider(type = OfficialAssistantSqlProvider.class, method = "findPreferred")
    OfficialAssistantRecord findPreferred(@Param("assistantPublicId") String assistantPublicId);

    @SelectProvider(type = OfficialAssistantSqlProvider.class, method = "findActive")
    OfficialAssistantRecord findActive(@Param("assistantPublicId") String assistantPublicId);

    @SelectProvider(type = OfficialAssistantSqlProvider.class, method = "findByConfigurationId")
    OfficialAssistantRecord findByConfigurationId(
            @Param("configurationPublicId") String configurationPublicId);

    @Insert("""
            INSERT INTO official_assistants (public_id, assistant_code, created_by)
            VALUES (#{publicId}, #{assistantCode}, #{createdBy})
            """)
    int insertAssistant(OfficialAssistantCreation creation);

    @Select("SELECT id FROM official_assistants WHERE public_id = #{publicId}")
    Long findAssistantIdByPublicId(@Param("publicId") String publicId);

    @Select("SELECT id FROM official_assistant_versions WHERE public_id = #{publicId}")
    Long findVersionIdByPublicId(@Param("publicId") String publicId);

    @Select("SELECT id FROM official_assistants WHERE assistant_code = #{code}")
    Long findAssistantIdByCode(@Param("code") String code);

    @Select("""
            SELECT COALESCE(MAX(configuration_version), 0)
            FROM official_assistant_versions
            WHERE assistant_id = #{assistantId}
            FOR UPDATE
            """)
    long maxVersionForUpdate(@Param("assistantId") long assistantId);

    @Insert("""
            INSERT INTO official_assistant_versions (
                public_id, assistant_id, configuration_version, status, name,
                role_summary, role_instruction, greeting, scene_code, billing_rule_key,
                avatar_url, avatar_resource_version, sort_order, created_by
            ) VALUES (
                #{publicId}, #{assistantId}, #{configurationVersion}, #{status}, #{name},
                #{roleSummary}, #{roleInstruction}, #{greeting}, #{sceneCode}, #{billingRuleKey},
                #{avatarUrl}, #{avatarResourceVersion}, #{sortOrder}, #{createdBy}
            )
            """)
    int insertVersion(OfficialAssistantVersionCreation creation);

    @Update("""
            UPDATE official_assistant_versions
            SET name = #{name}, role_summary = #{roleSummary},
                role_instruction = #{roleInstruction}, greeting = #{greeting},
                scene_code = #{sceneCode}, billing_rule_key = #{billingRuleKey},
                avatar_url = #{avatarUrl}, avatar_resource_version = #{avatarResourceVersion},
                sort_order = #{sortOrder}, version = version + 1
            WHERE id = #{id} AND status = 'DRAFT' AND version = #{version}
            """)
    int updateDraft(OfficialAssistantDraftUpdate update);

    @Update("""
            UPDATE official_assistant_versions
            SET avatar_url = #{avatarUrl},
                avatar_resource_version = #{avatarResourceVersion},
                version = version + 1
            WHERE id = #{id} AND status = 'DRAFT' AND version = #{version}
            """)
    int updateDraftAvatar(OfficialAssistantAvatarUpdate update);

    @Update("""
            UPDATE official_assistant_versions
            SET role_instruction = #{roleInstruction}, version = version + 1
            WHERE id = #{id} AND status = 'DRAFT' AND version = #{version}
            """)
    int updateDraftInstruction(
            @Param("id") long id,
            @Param("roleInstruction") String roleInstruction,
            @Param("version") long version);

    @Update("""
            UPDATE official_assistant_versions
            SET sort_order = #{sortOrder}, version = version + 1
            WHERE id = #{id} AND status IN ('DRAFT', 'ACTIVE') AND version = #{version}
            """)
    int updateOrder(OfficialAssistantOrderUpdate update);

    @Update("""
            UPDATE official_assistant_versions
            SET status = 'DISABLED', disabled_at = #{disabledAt}, version = version + 1
            WHERE assistant_id = #{assistantId} AND status = 'ACTIVE' AND id <> #{exceptId}
            """)
    int disableOtherActive(
            @Param("assistantId") long assistantId,
            @Param("exceptId") long exceptId,
            @Param("disabledAt") OffsetDateTime disabledAt);

    @Update("""
            UPDATE official_assistant_versions
            SET status = 'ACTIVE', published_at = #{publishedAt}, disabled_at = NULL,
                version = version + 1
            WHERE id = #{id} AND status = 'DRAFT' AND version = #{version}
            """)
    int publish(
            @Param("id") long id,
            @Param("version") long version,
            @Param("publishedAt") OffsetDateTime publishedAt);
}
