package com.dongclaw.backend.module.skill.mapper;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.module.skill.mapper.provider.SkillCatalogSqlProvider;
import com.dongclaw.backend.module.skill.model.command.SkillCommands;
import com.dongclaw.backend.module.skill.model.query.ClientSkillQuery;
import com.dongclaw.backend.module.skill.model.record.SkillRecords;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.SelectProvider;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface SkillCatalogMapper {

    @Insert("""
            INSERT INTO skill_categories (
                public_id, category_key, label, sort_order, created_by
            ) VALUES (
                #{publicId}, #{categoryKey}, #{label}, #{sortOrder}, #{createdBy}
            )
            """)
    int insertCategory(SkillCommands.CreateCategory creation);

    @Select("SELECT COUNT(*) FROM skill_categories WHERE category_key = #{categoryKey}")
    long countCategoryKey(@Param("categoryKey") String categoryKey);

    @Select("""
            SELECT c.id, c.public_id, c.category_key, c.label, c.status,
                   c.sort_order, COUNT(s.id) AS skill_count, c.version
            FROM skill_categories c
            LEFT JOIN skills s ON s.category_id = c.id AND s.status <> 'REMOVED'
            WHERE c.public_id = #{publicId}
            GROUP BY c.id
            """)
    SkillRecords.Category findCategory(@Param("publicId") String publicId);

    @SelectProvider(type = SkillCatalogSqlProvider.class, method = "listCategories")
    List<SkillRecords.Category> listCategories(@Param("activeOnly") boolean activeOnly);

    @Insert("""
            INSERT INTO skills (
                public_id, skill_key, category_id, name, summary, description,
                icon_url, publisher, publisher_verified, permission_level, created_by
            ) VALUES (
                #{publicId}, #{skillKey}, #{categoryId}, #{name}, #{summary}, #{description},
                #{iconUrl}, #{publisher}, #{publisherVerified}, #{permissionLevel}, #{createdBy}
            )
            """)
    int insertSkill(SkillCommands.CreateSkill creation);

    @Select("SELECT COUNT(*) FROM skills WHERE skill_key = #{skillKey}")
    long countSkillKey(@Param("skillKey") String skillKey);

    @SelectProvider(type = SkillCatalogSqlProvider.class, method = "adminPage")
    List<SkillRecords.Skill> adminPage(PageQuery query);

    @SelectProvider(type = SkillCatalogSqlProvider.class, method = "adminCount")
    long adminCount(PageQuery query);

    @SelectProvider(type = SkillCatalogSqlProvider.class, method = "clientPage")
    List<SkillRecords.Skill> clientPage(ClientSkillQuery query);

    @SelectProvider(type = SkillCatalogSqlProvider.class, method = "clientCount")
    long clientCount(ClientSkillQuery query);

    @SelectProvider(type = SkillCatalogSqlProvider.class, method = "findByPublicId")
    SkillRecords.Skill findByPublicId(@Param("publicId") String publicId);

    @SelectProvider(type = SkillCatalogSqlProvider.class, method = "findByPublicIdForUpdate")
    SkillRecords.Skill findByPublicIdForUpdate(@Param("publicId") String publicId);

    @Select("SELECT id FROM skills WHERE public_id = #{publicId}")
    Long findId(@Param("publicId") String publicId);

    @Update("""
            UPDATE skills
            SET status = CASE
                    WHEN status IN ('PUBLISHED', 'PAUSED') THEN status
                    ELSE 'READY_TO_PUBLISH'
                END,
                version = version + 1
            WHERE id = #{id} AND status <> 'REMOVED' AND version = #{version}
            """)
    int markReady(
            @Param("id") long id,
            @Param("version") long version);

    @Update("""
            UPDATE skills
            SET current_version_id = #{versionId}, status = 'PUBLISHED',
                paused_at = NULL, version = version + 1
            WHERE id = #{id} AND status IN ('READY_TO_PUBLISH', 'PUBLISHED', 'PAUSED')
              AND version = #{version}
            """)
    int publish(
            @Param("id") long id,
            @Param("versionId") long versionId,
            @Param("version") long version);

    @Update("""
            UPDATE skills
            SET status = 'PAUSED', paused_at = #{now}, version = version + 1
            WHERE id = #{id} AND status = 'PUBLISHED' AND version = #{version}
            """)
    int pause(
            @Param("id") long id,
            @Param("version") long version,
            @Param("now") OffsetDateTime now);

    @Update("""
            UPDATE skills
            SET status = 'REMOVED', removed_at = #{now}, version = version + 1
            WHERE id = #{id} AND status <> 'REMOVED' AND version = #{version}
            """)
    int remove(
            @Param("id") long id,
            @Param("version") long version,
            @Param("now") OffsetDateTime now);
}
