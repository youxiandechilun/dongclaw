package com.dongclaw.backend.module.avatar.mapper;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.module.avatar.mapper.provider.AvatarResourceSqlProvider;
import com.dongclaw.backend.module.avatar.model.command.AvatarResourceCreation;
import com.dongclaw.backend.module.avatar.model.command.AvatarResourceUpdate;
import com.dongclaw.backend.module.avatar.model.record.AvatarContentRecord;
import com.dongclaw.backend.module.avatar.model.record.AvatarResourceRecord;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.SelectProvider;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface AvatarResourceMapper {

    @Select("SELECT id FROM users WHERE id = #{userId} FOR UPDATE")
    Long lockOwner(@Param("userId") long userId);

    @Select("SELECT COUNT(*) FROM avatar_resources WHERE status <> 'DELETED'")
    long count();

    @SelectProvider(type = AvatarResourceSqlProvider.class, method = "page")
    List<AvatarResourceRecord> page(PageQuery query);

    @SelectProvider(type = AvatarResourceSqlProvider.class, method = "findByPublicId")
    AvatarResourceRecord findByPublicId(@Param("publicId") String publicId);

    @SelectProvider(type = AvatarResourceSqlProvider.class, method = "findByPublicIdForUpdate")
    AvatarResourceRecord findByPublicIdForUpdate(@Param("publicId") String publicId);

    @SelectProvider(type = AvatarResourceSqlProvider.class, method = "listActiveLibrary")
    List<AvatarResourceRecord> listActiveLibrary();

    @Insert("""
            INSERT INTO avatar_resources (
                public_id, owner_user_id, group_id, source, label, media_type,
                byte_size, width, height, content_sha256, content, status,
                sort_order, uploaded_by_admin
            ) VALUES (
                #{publicId}, #{ownerUserId}, #{groupId}, #{source}, #{label}, #{mediaType},
                #{byteSize}, #{width}, #{height}, #{contentSha256}, #{content}, #{status},
                #{sortOrder}, #{uploadedByAdmin}
            )
            """)
    int insert(AvatarResourceCreation creation);

    @Select("SELECT id FROM avatar_resources WHERE public_id = #{publicId}")
    Long findId(@Param("publicId") String publicId);

    @Select("""
            SELECT id FROM avatar_resources
            WHERE public_id = #{publicId} AND status = 'ACTIVE'
              AND (owner_user_id IS NULL OR owner_user_id = #{userId})
            """)
    Long findUsableId(
            @Param("publicId") String publicId,
            @Param("userId") long userId);

    @Select("""
            SELECT id FROM avatar_resources
            WHERE public_id = #{publicId} AND status = 'ACTIVE'
              AND source = 'ADMIN_UPLOAD' AND owner_user_id IS NULL
            """)
    Long findPlatformLibraryId(@Param("publicId") String publicId);

    @Update("""
            UPDATE avatar_resources
            SET group_id = #{groupId}, label = #{label}, sort_order = #{sortOrder},
                status = #{status}, version = version + 1
            WHERE id = #{id} AND version = #{version} AND status <> 'DELETED'
            """)
    int update(AvatarResourceUpdate update);

    @Update("""
            UPDATE avatar_resources
            SET status = 'DELETED', version = version + 1
            WHERE id = #{id} AND version = #{version} AND status <> 'DELETED'
            """)
    int softDelete(@Param("id") long id, @Param("version") long version);

    @Update("""
            UPDATE avatar_resources
            SET status = #{status}, reviewed_by = #{administratorId},
                review_reason = #{reason}, reviewed_at = #{reviewedAt}, version = version + 1
            WHERE id = #{id} AND status = 'PENDING_REVIEW' AND version = #{version}
            """)
    int decideReview(
            @Param("id") long id,
            @Param("version") long version,
            @Param("status") String status,
            @Param("administratorId") long administratorId,
            @Param("reason") String reason,
            @Param("reviewedAt") OffsetDateTime reviewedAt);

    @Select("""
            SELECT public_id, media_type, content_sha256, resource_version, content
            FROM avatar_resources
            WHERE public_id = #{publicId} AND status = 'ACTIVE'
            """)
    AvatarContentRecord findPublicContent(@Param("publicId") String publicId);

    @Select("""
            SELECT public_id, media_type, content_sha256, resource_version, content
            FROM avatar_resources
            WHERE public_id = #{publicId} AND status <> 'DELETED'
            """)
    AvatarContentRecord findAdministrativeContent(@Param("publicId") String publicId);

    @Select("""
            SELECT public_id, media_type, content_sha256, resource_version, content
            FROM avatar_resources
            WHERE public_id = #{publicId} AND owner_user_id = #{userId} AND status <> 'DELETED'
            """)
    AvatarContentRecord findOwnedContent(
            @Param("publicId") String publicId,
            @Param("userId") long userId);

    @Select("""
            SELECT public_id, media_type, content_sha256, resource_version, content
            FROM avatar_resources
            WHERE id = #{id} AND status <> 'DELETED'
            """)
    AvatarContentRecord findContentById(@Param("id") long id);

    @Select("""
            SELECT COUNT(*) FROM avatar_resources
            WHERE owner_user_id = #{userId} AND source = 'USER_UPLOAD'
              AND created_at >= #{startAt} AND created_at < #{endAt}
            """)
    long countUserUploads(
            @Param("userId") long userId,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endAt") OffsetDateTime endAt);
}
