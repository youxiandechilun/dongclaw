package com.dongclaw.backend.module.content.mapper;

import com.dongclaw.backend.module.content.model.ContentCommands;
import com.dongclaw.backend.module.content.model.ContentEnums;
import com.dongclaw.backend.module.content.model.ContentRecords;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface AnnouncementMapper {

    String FIELDS = """
            SELECT id, public_id, announcement_type, title, body, audience,
                   requires_acknowledgement, minimum_client_version,
                   display_starts_at, display_ends_at, expected_reach, status,
                   published_at, stopped_at, version, created_at, updated_at
            FROM client_announcements
            """;

    @Insert("""
            INSERT INTO client_announcements (
                public_id, announcement_type, title, body, audience,
                requires_acknowledgement, minimum_client_version,
                display_starts_at, display_ends_at, created_by
            ) VALUES (
                #{publicId}, #{announcementType}, #{title}, #{body}, #{audience},
                #{requiresAcknowledgement}, #{minimumClientVersion},
                #{displayStartsAt}, #{displayEndsAt}, #{createdBy}
            )
            """)
    int insert(ContentCommands.CreateAnnouncement creation);

    @Select(FIELDS + " WHERE public_id = #{publicId}")
    ContentRecords.Announcement find(@Param("publicId") String publicId);

    @Select(FIELDS + " ORDER BY created_at DESC, id DESC LIMIT #{limit} OFFSET #{offset}")
    List<ContentRecords.Announcement> page(
            @Param("limit") int limit, @Param("offset") int offset);

    @Select("SELECT COUNT(*) FROM client_announcements")
    long count();

    @Update("""
            UPDATE client_announcements
            SET announcement_type = #{type}, title = #{title}, body = #{body},
                audience = #{audience}, requires_acknowledgement = #{requiresAcknowledgement},
                minimum_client_version = #{minimumClientVersion},
                display_starts_at = #{displayStartsAt}, display_ends_at = #{displayEndsAt},
                version = version + 1
            WHERE id = #{id} AND status = 'DRAFT' AND version = #{version}
            """)
    int update(
            @Param("id") long id, @Param("version") long version,
            @Param("type") ContentEnums.AnnouncementType type,
            @Param("title") String title, @Param("body") String body,
            @Param("audience") ContentEnums.Audience audience,
            @Param("requiresAcknowledgement") boolean requiresAcknowledgement,
            @Param("minimumClientVersion") String minimumClientVersion,
            @Param("displayStartsAt") OffsetDateTime displayStartsAt,
            @Param("displayEndsAt") OffsetDateTime displayEndsAt);

    @Select("""
            SELECT COUNT(*) FROM users
            WHERE status = 'ACTIVE'
              AND (#{audience} = 'ALL_USERS'
                   OR (#{audience} = 'NEW_USERS' AND created_at >= #{startsAt})
                   OR (#{audience} = 'EXISTING_USERS' AND created_at < #{startsAt}))
            """)
    long expectedReach(
            @Param("audience") ContentEnums.Audience audience,
            @Param("startsAt") OffsetDateTime startsAt);

    @Update("""
            UPDATE client_announcements
            SET status = 'PUBLISHED', expected_reach = #{expectedReach},
                published_at = #{now}, version = version + 1
            WHERE id = #{id} AND status = 'DRAFT' AND version = #{version}
            """)
    int publish(
            @Param("id") long id, @Param("version") long version,
            @Param("expectedReach") long expectedReach,
            @Param("now") OffsetDateTime now);

    @Update("""
            UPDATE client_announcements
            SET status = 'STOPPED', stopped_at = #{now}, version = version + 1
            WHERE id = #{id} AND status = 'PUBLISHED' AND version = #{version}
            """)
    int stop(
            @Param("id") long id, @Param("version") long version,
            @Param("now") OffsetDateTime now);

    @Select(FIELDS + """
             WHERE status = 'PUBLISHED'
               AND display_starts_at <= #{now}
               AND (display_ends_at IS NULL OR display_ends_at > #{now})
               AND EXISTS (
                   SELECT 1 FROM users user
                   WHERE user.id = #{userId}
                     AND (audience = 'ALL_USERS'
                          OR (audience = 'NEW_USERS'
                              AND user.created_at >= display_starts_at)
                          OR (audience = 'EXISTING_USERS'
                              AND user.created_at < display_starts_at))
               )
             ORDER BY published_at DESC
            """)
    List<ContentRecords.Announcement> activeForUser(
            @Param("userId") long userId, @Param("now") OffsetDateTime now);
}
