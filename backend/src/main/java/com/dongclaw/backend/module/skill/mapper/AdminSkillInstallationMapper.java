package com.dongclaw.backend.module.skill.mapper;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.module.skill.model.record.SkillInstallationRecords;
import com.dongclaw.backend.module.skill.mapper.provider.SkillInstallationSqlProvider;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface AdminSkillInstallationMapper {

    @Select("""
            SELECT COUNT(*)
            FROM skill_installations installation
            INNER JOIN users user_account ON user_account.id = installation.user_id
            WHERE user_account.public_id = #{userId}
            """)
    long countByUser(@Param("userId") String userId);

    @Select(SkillInstallationSqlProvider.INSTALLATION_FIELDS + """
            INNER JOIN users user_account ON user_account.id = i.user_id
            WHERE user_account.public_id = #{userId}
            ORDER BY i.updated_at DESC, i.id DESC
            LIMIT #{query.pageSize} OFFSET #{query.offset}
            """)
    List<SkillInstallationRecords.Installation> pageByUser(
            @Param("userId") String userId,
            @Param("query") PageQuery query);
}
