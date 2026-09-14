package com.dongclaw.backend.module.userauth.mapper;

import com.dongclaw.backend.module.userauth.model.session.UserSessionCreation;
import com.dongclaw.backend.module.userauth.model.session.UserSessionRecord;
import com.dongclaw.backend.module.userauth.model.session.UserSessionRotation;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface UserSessionMapper {

    @Insert("""
            INSERT INTO user_sessions (
                public_id, user_id, access_token_hash, refresh_token_hash,
                access_expires_at, refresh_expires_at, inactive_expires_at,
                client_ip_hash, last_used_at
            )
            VALUES (
                #{publicId}, #{userId}, #{accessTokenHash}, #{refreshTokenHash},
                #{accessExpiresAt}, #{refreshExpiresAt}, #{inactiveExpiresAt},
                #{clientIpHash}, #{lastUsedAt}
            )
            """)
    int insert(UserSessionCreation creation);

    @Select("""
            SELECT s.id AS session_id, s.public_id AS session_public_id,
                   u.id AS user_id, u.public_id AS user_public_id, u.phone,
                   u.nickname, u.avatar_resource_public_id, u.status AS user_status,
                   u.profile_completed, s.access_expires_at, s.refresh_expires_at,
                   s.inactive_expires_at, s.revoked_at, s.last_used_at, s.version
            FROM user_sessions s
            INNER JOIN users u ON u.id = s.user_id
            WHERE s.access_token_hash = #{accessTokenHash}
            """)
    UserSessionRecord findByAccessTokenHash(
            @Param("accessTokenHash") String accessTokenHash);

    @Select("""
            SELECT s.id AS session_id, s.public_id AS session_public_id,
                   u.id AS user_id, u.public_id AS user_public_id, u.phone,
                   u.nickname, u.avatar_resource_public_id, u.status AS user_status,
                   u.profile_completed, s.access_expires_at, s.refresh_expires_at,
                   s.inactive_expires_at, s.revoked_at, s.last_used_at, s.version
            FROM user_sessions s
            INNER JOIN users u ON u.id = s.user_id
            WHERE s.refresh_token_hash = #{refreshTokenHash}
            FOR UPDATE
            """)
    UserSessionRecord findByRefreshTokenHashForUpdate(
            @Param("refreshTokenHash") String refreshTokenHash);

    @Select("""
            SELECT id
            FROM user_sessions
            WHERE user_id = #{userId}
              AND revoked_at IS NULL
              AND refresh_expires_at > #{now}
              AND inactive_expires_at > #{now}
            ORDER BY last_used_at ASC, id ASC
            """)
    List<Long> findActiveIds(
            @Param("userId") long userId,
            @Param("now") OffsetDateTime now);

    @Update("""
            UPDATE user_sessions
            SET access_token_hash = #{accessTokenHash},
                refresh_token_hash = #{refreshTokenHash},
                access_expires_at = #{accessExpiresAt},
                refresh_expires_at = #{refreshExpiresAt},
                inactive_expires_at = #{inactiveExpiresAt},
                last_used_at = #{rotatedAt},
                version = version + 1
            WHERE id = #{sessionId}
              AND refresh_token_hash = #{expectedRefreshTokenHash}
              AND revoked_at IS NULL
              AND version = #{version}
            """)
    int rotate(UserSessionRotation rotation);

    @Update("""
            UPDATE user_sessions
            SET last_used_at = #{usedAt},
                inactive_expires_at = #{inactiveExpiresAt},
                version = version + 1
            WHERE id = #{sessionId}
              AND revoked_at IS NULL
            """)
    int touch(
            @Param("sessionId") long sessionId,
            @Param("usedAt") OffsetDateTime usedAt,
            @Param("inactiveExpiresAt") OffsetDateTime inactiveExpiresAt);

    @Update("""
            UPDATE user_sessions
            SET revoked_at = #{revokedAt},
                version = version + 1
            WHERE id = #{sessionId}
              AND revoked_at IS NULL
            """)
    int revoke(
            @Param("sessionId") long sessionId,
            @Param("revokedAt") OffsetDateTime revokedAt);
}
