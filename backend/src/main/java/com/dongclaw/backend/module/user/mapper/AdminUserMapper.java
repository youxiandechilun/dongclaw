package com.dongclaw.backend.module.user.mapper;

import com.dongclaw.backend.module.user.model.enums.UserStatus;
import com.dongclaw.backend.module.user.model.record.AdminUserSummaryRecord;
import com.dongclaw.backend.module.user.model.record.UserCreation;
import com.dongclaw.backend.module.user.model.request.AdminUserPageQuery;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.SelectProvider;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface AdminUserMapper {

    @Insert("""
            INSERT INTO users (public_id, email, phone, password_hash, status)
            VALUES (#{publicId}, #{email}, #{phone}, #{passwordHash}, #{status})
            """)
    int insert(UserCreation creation);

    @SelectProvider(type = AdminUserSqlProvider.class, method = "pageBy")
    List<AdminUserSummaryRecord> pageBy(AdminUserPageQuery query);

    @SelectProvider(type = AdminUserSqlProvider.class, method = "countBy")
    long countBy(AdminUserPageQuery query);

    @Select("""
            SELECT u.id, u.public_id, u.email, u.phone, u.status, u.last_active_at,
                   u.status_reason, u.created_at, u.version,
                   COALESCE(pa.available_points, 0) AS available_points,
                   COALESCE(pa.version, 0) AS point_account_version,
                   COALESCE((
                       SELECT SUM(ro.amount_fen)
                       FROM recharge_orders ro
                       WHERE ro.user_id = u.id
                         AND ro.status IN ('PAID', 'CREDITED', 'REFUNDING')
                   ), 0) AS total_recharge_fen,
                   COALESCE((
                       SELECT SUM(-pt.points_delta)
                       FROM point_transactions pt
                       WHERE pt.account_id = pa.id
                         AND pt.points_delta < 0
                   ), 0) AS total_consumed_points,
                   COALESCE((
                       SELECT COUNT(*)
                       FROM ai_tasks task
                       WHERE task.user_id = u.id
                   ), 0) AS task_count
            FROM users u
            LEFT JOIN point_accounts pa ON pa.user_id = u.id
            WHERE u.public_id = #{publicId}
            """)
    AdminUserSummaryRecord findSummaryByPublicId(@Param("publicId") String publicId);

    @Update("""
            UPDATE users
            SET status = #{targetStatus},
                status_reason = #{reason},
                status_changed_by = #{administratorId},
                status_changed_at = #{changedAt},
                version = version + 1
            WHERE id = #{id}
              AND status = #{expectedStatus}
            """)
    int updateStatus(
            @Param("id") long id,
            @Param("expectedStatus") UserStatus expectedStatus,
            @Param("targetStatus") UserStatus targetStatus,
            @Param("reason") String reason,
            @Param("administratorId") long administratorId,
            @Param("changedAt") OffsetDateTime changedAt);
}
