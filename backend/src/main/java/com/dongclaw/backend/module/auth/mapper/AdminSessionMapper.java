package com.dongclaw.backend.module.auth.mapper;

import com.dongclaw.backend.module.auth.model.record.AdminSessionCreation;
import com.dongclaw.backend.module.auth.model.record.AdminSessionRecord;
import com.dongclaw.backend.module.auth.model.record.AdminSessionRotation;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;

@Mapper
public interface AdminSessionMapper {

    @Insert("""
            INSERT INTO admin_sessions (
                public_id, administrator_id, access_token_hash, refresh_token_hash,
                csrf_token_hash, access_expires_at, refresh_expires_at, last_used_at
            )
            VALUES (
                #{publicId}, #{administratorId}, #{accessTokenHash}, #{refreshTokenHash},
                #{csrfTokenHash}, #{accessExpiresAt}, #{refreshExpiresAt}, #{lastUsedAt}
            )
            """)
    int insert(AdminSessionCreation creation);

    @Select("""
            SELECT s.id AS session_id, s.public_id AS session_public_id,
                   a.id AS administrator_id, a.public_id AS administrator_public_id,
                   a.display_name, a.status AS administrator_status, s.csrf_token_hash,
                   s.access_expires_at, s.refresh_expires_at, s.revoked_at
            FROM admin_sessions s
            INNER JOIN administrators a ON a.id = s.administrator_id
            WHERE s.access_token_hash = #{accessTokenHash}
            """)
    AdminSessionRecord findByAccessTokenHash(@Param("accessTokenHash") String accessTokenHash);

    @Select("""
            SELECT s.id AS session_id, s.public_id AS session_public_id,
                   a.id AS administrator_id, a.public_id AS administrator_public_id,
                   a.display_name, a.status AS administrator_status, s.csrf_token_hash,
                   s.access_expires_at, s.refresh_expires_at, s.revoked_at
            FROM admin_sessions s
            INNER JOIN administrators a ON a.id = s.administrator_id
            WHERE s.refresh_token_hash = #{refreshTokenHash}
            """)
    AdminSessionRecord findByRefreshTokenHash(@Param("refreshTokenHash") String refreshTokenHash);

    @Update("""
            UPDATE admin_sessions
            SET access_token_hash = #{accessTokenHash},
                refresh_token_hash = #{refreshTokenHash},
                csrf_token_hash = #{csrfTokenHash},
                access_expires_at = #{accessExpiresAt},
                refresh_expires_at = #{refreshExpiresAt},
                last_used_at = #{rotatedAt}
            WHERE id = #{sessionId}
              AND refresh_token_hash = #{expectedRefreshTokenHash}
              AND revoked_at IS NULL
            """)
    int rotateTokens(AdminSessionRotation rotation);

    @Update("""
            UPDATE admin_sessions
            SET revoked_at = #{revokedAt}
            WHERE id = #{sessionId}
              AND revoked_at IS NULL
            """)
    int revokeById(@Param("sessionId") long sessionId, @Param("revokedAt") OffsetDateTime revokedAt);

    @Update("""
            UPDATE admin_sessions
            SET revoked_at = #{revokedAt}
            WHERE administrator_id = #{administratorId}
              AND id <> #{currentSessionId}
              AND revoked_at IS NULL
            """)
    int revokeOthers(
            @Param("administratorId") long administratorId,
            @Param("currentSessionId") long currentSessionId,
            @Param("revokedAt") OffsetDateTime revokedAt);
}
