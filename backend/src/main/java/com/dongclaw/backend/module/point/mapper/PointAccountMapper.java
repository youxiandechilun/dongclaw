package com.dongclaw.backend.module.point.mapper;

import com.dongclaw.backend.module.point.model.record.PointAccountRecord;
import com.dongclaw.backend.module.point.model.record.PointAccountCreation;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface PointAccountMapper {

    long TASK_CREDIT_FLOOR = -20L;

    @Insert("""
            INSERT INTO point_accounts (user_id, available_points, frozen_points)
            VALUES (#{userId}, #{availablePoints}, #{frozenPoints})
            """)
    int insert(PointAccountCreation creation);

    @Insert("""
            INSERT INTO point_accounts (user_id, available_points, frozen_points)
            VALUES (#{userId}, #{availablePoints}, #{frozenPoints})
            ON DUPLICATE KEY UPDATE
                user_id = point_accounts.user_id
            """)
    int ensureDevelopmentAccount(PointAccountCreation creation);

    @Select("""
            SELECT pa.id, pa.user_id, u.public_id AS user_public_id,
                   u.status AS user_status, pa.available_points,
                   pa.frozen_points, pa.version
            FROM point_accounts pa
            INNER JOIN users u ON u.id = pa.user_id
            WHERE u.public_id = #{userPublicId}
            """)
    PointAccountRecord findByUserPublicId(@Param("userPublicId") String userPublicId);

    @Select("""
            SELECT pa.id, pa.user_id, u.public_id AS user_public_id,
                   u.status AS user_status, pa.available_points,
                   pa.frozen_points, pa.version
            FROM point_accounts pa
            INNER JOIN users u ON u.id = pa.user_id
            WHERE pa.user_id = #{userId}
            """)
    PointAccountRecord findByUserId(@Param("userId") long userId);

    @Select("""
            SELECT pa.id, pa.user_id, u.public_id AS user_public_id,
                   u.status AS user_status, pa.available_points,
                   pa.frozen_points, pa.version
            FROM point_accounts pa
            INNER JOIN users u ON u.id = pa.user_id
            WHERE pa.user_id = #{userId}
            FOR UPDATE
            """)
    PointAccountRecord findByUserIdForUpdate(@Param("userId") long userId);

    @Update("""
            UPDATE point_accounts
            SET available_points = available_points + #{pointsDelta},
                version = version + 1
            WHERE id = #{accountId}
              AND version = #{expectedVersion}
              AND available_points + #{pointsDelta} >= -20
            """)
    int updateAvailablePoints(
            @Param("accountId") long accountId,
            @Param("expectedVersion") long expectedVersion,
            @Param("pointsDelta") long pointsDelta);

    @Update("""
            UPDATE point_accounts
            SET available_points = available_points - #{points},
                frozen_points = frozen_points + #{points}, version = version + 1
            WHERE id = #{accountId} AND version = #{expectedVersion}
              AND available_points >= #{points}
            """)
    int reserveRefundPoints(
            @Param("accountId") long accountId,
            @Param("expectedVersion") long expectedVersion,
            @Param("points") long points);

    @Update("""
            UPDATE point_accounts
            SET frozen_points = frozen_points - #{points}, version = version + 1
            WHERE id = #{accountId} AND version = #{expectedVersion}
              AND frozen_points >= #{points}
            """)
    int completeRefundPoints(
            @Param("accountId") long accountId,
            @Param("expectedVersion") long expectedVersion,
            @Param("points") long points);

    @Update("""
            UPDATE point_accounts
            SET available_points = available_points + #{points},
                frozen_points = frozen_points - #{points}, version = version + 1
            WHERE id = #{accountId} AND version = #{expectedVersion}
              AND frozen_points >= #{points}
            """)
    int releaseRefundPoints(
            @Param("accountId") long accountId,
            @Param("expectedVersion") long expectedVersion,
            @Param("points") long points);

    @Update("""
            UPDATE point_accounts
            SET available_points = available_points - #{points},
                frozen_points = frozen_points + #{points}, version = version + 1
            WHERE id = #{accountId} AND version = #{expectedVersion}
              AND available_points - #{points} >= -20
            """)
    int reserveTaskPoints(
            @Param("accountId") long accountId,
            @Param("expectedVersion") long expectedVersion,
            @Param("points") long points);

    @Update("""
            UPDATE point_accounts
            SET available_points = available_points + #{points},
                frozen_points = frozen_points - #{points}, version = version + 1
            WHERE id = #{accountId} AND version = #{expectedVersion}
              AND frozen_points >= #{points}
            """)
    int releaseTaskPoints(
            @Param("accountId") long accountId,
            @Param("expectedVersion") long expectedVersion,
            @Param("points") long points);

    @Update("""
            UPDATE point_accounts
            SET available_points = available_points + #{releasedPoints},
                frozen_points = frozen_points - #{reservedPoints}, version = version + 1
            WHERE id = #{accountId} AND version = #{expectedVersion}
              AND frozen_points >= #{reservedPoints}
              AND #{settledPoints} + #{releasedPoints} = #{reservedPoints}
              AND available_points + #{releasedPoints} >= -20
            """)
    int settleTaskPoints(
            @Param("accountId") long accountId,
            @Param("expectedVersion") long expectedVersion,
            @Param("reservedPoints") long reservedPoints,
            @Param("settledPoints") long settledPoints,
            @Param("releasedPoints") long releasedPoints);
}
