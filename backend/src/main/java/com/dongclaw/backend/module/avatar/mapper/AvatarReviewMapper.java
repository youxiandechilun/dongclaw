package com.dongclaw.backend.module.avatar.mapper;

import com.dongclaw.backend.module.avatar.mapper.provider.AvatarReviewSqlProvider;
import com.dongclaw.backend.module.avatar.model.command.AvatarReviewCreation;
import com.dongclaw.backend.module.avatar.model.record.AvatarReviewRecord;
import com.dongclaw.backend.module.avatar.model.request.admin.AvatarReviewPageQuery;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.SelectProvider;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface AvatarReviewMapper {

    @SelectProvider(type = AvatarReviewSqlProvider.class, method = "count")
    long count(AvatarReviewPageQuery query);

    @SelectProvider(type = AvatarReviewSqlProvider.class, method = "page")
    List<AvatarReviewRecord> page(AvatarReviewPageQuery query);

    @SelectProvider(type = AvatarReviewSqlProvider.class, method = "findByPublicIdForUpdate")
    AvatarReviewRecord findByPublicIdForUpdate(@Param("publicId") String publicId);

    @SelectProvider(type = AvatarReviewSqlProvider.class, method = "findByPublicId")
    AvatarReviewRecord findByPublicId(@Param("publicId") String publicId);

    @Insert("""
            INSERT INTO avatar_reviews (public_id, resource_id, user_id)
            VALUES (#{publicId}, #{resourceId}, #{userId})
            """)
    int insert(AvatarReviewCreation creation);

    @Update("""
            UPDATE avatar_reviews
            SET status = #{status}, decision_reason = #{reason},
                reviewed_by = #{administratorId}, reviewed_at = #{reviewedAt},
                version = version + 1
            WHERE id = #{id} AND status = 'PENDING' AND version = #{version}
            """)
    int decide(
            @Param("id") long id,
            @Param("version") long version,
            @Param("status") String status,
            @Param("reason") String reason,
            @Param("administratorId") long administratorId,
            @Param("reviewedAt") OffsetDateTime reviewedAt);
}
