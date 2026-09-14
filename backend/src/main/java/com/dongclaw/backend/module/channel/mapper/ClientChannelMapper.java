package com.dongclaw.backend.module.channel.mapper;

import com.dongclaw.backend.module.channel.mapper.provider.AdminChannelSqlProvider;
import com.dongclaw.backend.module.channel.model.command.ChannelCommands;
import com.dongclaw.backend.module.channel.model.record.ChannelRecords;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface ClientChannelMapper {

    @Select("""
            SELECT channel.id AS channel_id, channel.public_id AS channel_public_id,
                   version.id AS channel_version_id, channel.platform_key,
                   version.name AS channel_name, version.icon_url,
                   version.gateway_base_url, version.callback_path,
                   binding.public_id AS binding_public_id,
                   binding.masked_identity, binding.created_at AS bound_at
            FROM chat_channels channel
            INNER JOIN chat_channel_versions version
                ON version.channel_id = channel.id AND version.status = 'ACTIVE'
            LEFT JOIN chat_bindings binding
                ON binding.channel_id = channel.id AND binding.user_id = #{userId}
               AND binding.status = 'ACTIVE'
            ORDER BY channel.platform_key
            """)
    List<ChannelRecords.OverviewItem> listActive(@Param("userId") long userId);

    @Select(AdminChannelSqlProvider.FIELDS + " WHERE channel.public_id = #{publicId} AND version.status = 'ACTIVE'")
    ChannelRecords.Configuration findActive(@Param("publicId") String publicId);

    @Insert("""
            INSERT IGNORE INTO chat_binding_sessions (
                public_id, user_id, channel_id, channel_version_id,
                token_hash, idempotency_key_hash, request_fingerprint, expires_at
            ) VALUES (
                #{publicId}, #{userId}, #{channelId}, #{channelVersionId},
                #{tokenHash}, #{idempotencyKeyHash}, #{requestFingerprint}, #{expiresAt}
            )
            """)
    int insertBindingSession(ChannelCommands.CreateBindingSession creation);

    @Select("""
            SELECT session.id, session.public_id, session.user_id, session.channel_id,
                   channel.public_id AS channel_public_id, version.name AS channel_name,
                   channel.platform_key, session.channel_version_id, session.token_hash,
                   session.idempotency_key_hash, session.request_fingerprint,
                   session.status, session.platform_identity_hash,
                   session.masked_nickname, session.masked_account_tail,
                   session.platform_avatar_url, session.failure_code,
                   session.expires_at, session.scanned_at, session.confirmed_at,
                   session.completed_at, session.version,
                   session.created_at, session.updated_at
            FROM chat_binding_sessions session
            INNER JOIN chat_channels channel ON channel.id = session.channel_id
            INNER JOIN chat_channel_versions version ON version.id = session.channel_version_id
            WHERE session.user_id = #{userId} AND session.public_id = #{publicId}
            """)
    ChannelRecords.BindingSession findBindingSession(
            @Param("userId") long userId, @Param("publicId") String publicId);

    @Select("""
            SELECT session.id, session.public_id, session.user_id, session.channel_id,
                   channel.public_id AS channel_public_id, version.name AS channel_name,
                   channel.platform_key, session.channel_version_id, session.token_hash,
                   session.idempotency_key_hash, session.request_fingerprint,
                   session.status, session.platform_identity_hash,
                   session.masked_nickname, session.masked_account_tail,
                   session.platform_avatar_url, session.failure_code,
                   session.expires_at, session.scanned_at, session.confirmed_at,
                   session.completed_at, session.version,
                   session.created_at, session.updated_at
            FROM chat_binding_sessions session
            INNER JOIN chat_channels channel ON channel.id = session.channel_id
            INNER JOIN chat_channel_versions version ON version.id = session.channel_version_id
            WHERE session.user_id = #{userId} AND session.idempotency_key_hash = #{hash}
            """)
    ChannelRecords.BindingSession findBindingSessionByHash(
            @Param("userId") long userId, @Param("hash") String hash);

    @Select("""
            SELECT session.id, session.public_id, session.user_id, session.channel_id,
                   channel.public_id AS channel_public_id, version.name AS channel_name,
                   channel.platform_key, session.channel_version_id, session.token_hash,
                   session.idempotency_key_hash, session.request_fingerprint,
                   session.status, session.platform_identity_hash,
                   session.masked_nickname, session.masked_account_tail,
                   session.platform_avatar_url, session.failure_code,
                   session.expires_at, session.scanned_at, session.confirmed_at,
                   session.completed_at, session.version,
                   session.created_at, session.updated_at
            FROM chat_binding_sessions session
            INNER JOIN chat_channels channel ON channel.id = session.channel_id
            INNER JOIN chat_channel_versions version ON version.id = session.channel_version_id
            WHERE session.user_id = #{userId} AND session.public_id = #{publicId}
            FOR UPDATE
            """)
    ChannelRecords.BindingSession findBindingSessionForUpdate(
            @Param("userId") long userId, @Param("publicId") String publicId);

    @Update("""
            UPDATE chat_binding_sessions
            SET status = 'EXPIRED', completed_at = #{now}, version = version + 1
            WHERE id = #{id} AND status IN ('WAITING_SCAN', 'SCANNED', 'WAITING_CONFIRMATION')
              AND expires_at <= #{now} AND version = #{version}
            """)
    int expireBindingSession(
            @Param("id") long id, @Param("version") long version,
            @Param("now") OffsetDateTime now);

    @Insert("""
            INSERT IGNORE INTO chat_bindings (
                public_id, user_id, channel_id, binding_session_id,
                platform_identity_hash, masked_identity
            ) VALUES (
                #{publicId}, #{userId}, #{channelId}, #{bindingSessionId},
                #{platformIdentityHash}, #{maskedIdentity}
            )
            """)
    int insertBinding(ChannelCommands.CreateBinding creation);

    @Update("""
            UPDATE chat_binding_sessions
            SET status = 'BOUND', confirmed_at = #{now}, completed_at = #{now},
                version = version + 1
            WHERE id = #{id} AND status = 'WAITING_CONFIRMATION'
              AND expires_at > #{now} AND version = #{version}
            """)
    int completeBindingSession(
            @Param("id") long id, @Param("version") long version,
            @Param("now") OffsetDateTime now);

    @Update("""
            UPDATE chat_binding_sessions
            SET status = 'CANCELLED', confirmed_at = #{now}, completed_at = #{now},
                version = version + 1
            WHERE id = #{id} AND status IN ('WAITING_SCAN', 'SCANNED', 'WAITING_CONFIRMATION')
              AND version = #{version}
            """)
    int cancelBindingSession(
            @Param("id") long id, @Param("version") long version,
            @Param("now") OffsetDateTime now);

    @Update("""
            UPDATE chat_bindings binding
            INNER JOIN chat_channels channel ON channel.id = binding.channel_id
            SET binding.status = 'REVOKED', binding.revoked_at = #{now},
                binding.revoked_by_type = 'USER', binding.version = binding.version + 1
            WHERE binding.user_id = #{userId} AND channel.public_id = #{channelPublicId}
              AND binding.status = 'ACTIVE'
            """)
    int unbind(
            @Param("userId") long userId,
            @Param("channelPublicId") String channelPublicId,
            @Param("now") OffsetDateTime now);

    @Select("""
            SELECT COUNT(*) FROM client_presence_sessions
            WHERE user_id = #{userId} AND status = 'ONLINE'
              AND self_check_passed = TRUE AND expires_at > #{now}
            """)
    long countOnline(@Param("userId") long userId, @Param("now") OffsetDateTime now);

    @Select("""
            SELECT COUNT(*) FROM chat_bindings
            WHERE channel_id = #{channelId} AND platform_identity_hash = #{identityHash}
              AND status = 'ACTIVE'
            """)
    long countActiveIdentity(
            @Param("channelId") long channelId,
            @Param("identityHash") String identityHash);

    @Select("""
            SELECT COUNT(*) FROM chat_bindings
            WHERE channel_id = #{channelId} AND user_id = #{userId}
              AND status = 'ACTIVE'
            """)
    long countActiveUserBinding(
            @Param("channelId") long channelId, @Param("userId") long userId);

    @Select("""
            SELECT d.id FROM usb_devices d
            INNER JOIN device_bindings binding ON binding.device_id = d.id
            WHERE d.public_id = #{devicePublicId} AND binding.user_id = #{userId}
              AND d.status = 'ACTIVE' AND binding.status = 'ACTIVE'
            """)
    Long findActiveDeviceId(
            @Param("userId") long userId,
            @Param("devicePublicId") String devicePublicId);

    @Update("""
            UPDATE client_presence_sessions
            SET status = 'OFFLINE', disconnected_at = #{now}, version = version + 1
            WHERE user_id = #{userId} AND status = 'ONLINE'
            """)
    int disconnectOnline(
            @Param("userId") long userId, @Param("now") OffsetDateTime now);

    @Insert("""
            INSERT INTO client_presence_sessions (
                public_id, user_id, device_id, connection_token_hash,
                client_version, self_check_passed, last_heartbeat_at, expires_at
            ) VALUES (
                #{publicId}, #{userId}, #{deviceId}, #{connectionTokenHash},
                #{clientVersion}, #{selfCheckPassed}, #{lastHeartbeatAt}, #{expiresAt}
            )
            """)
    int insertPresence(ChannelCommands.CreatePresence creation);

    @Select("""
            SELECT id, public_id, user_id, device_id, connection_token_hash,
                   client_version, self_check_passed, status,
                   last_heartbeat_at, expires_at, version
            FROM client_presence_sessions
            WHERE user_id = #{userId} AND public_id = #{publicId}
            """)
    ChannelRecords.Presence findPresence(
            @Param("userId") long userId, @Param("publicId") String publicId);

    @Update("""
            UPDATE client_presence_sessions
            SET last_heartbeat_at = #{now}, expires_at = #{expiresAt},
                self_check_passed = #{selfCheckPassed}, version = version + 1
            WHERE id = #{id} AND status = 'ONLINE'
              AND connection_token_hash = #{tokenHash} AND version = #{version}
            """)
    int heartbeat(
            @Param("id") long id, @Param("version") long version,
            @Param("tokenHash") String tokenHash,
            @Param("selfCheckPassed") boolean selfCheckPassed,
            @Param("now") OffsetDateTime now,
            @Param("expiresAt") OffsetDateTime expiresAt);

    @Update("""
            UPDATE client_presence_sessions
            SET status = 'OFFLINE', disconnected_at = #{now}, version = version + 1
            WHERE id = #{id} AND status = 'ONLINE'
              AND connection_token_hash = #{tokenHash} AND version = #{version}
            """)
    int disconnectPresence(
            @Param("id") long id, @Param("version") long version,
            @Param("tokenHash") String tokenHash, @Param("now") OffsetDateTime now);

    @Update("""
            UPDATE client_presence_sessions
            SET status = 'OFFLINE', disconnected_at = #{now}, version = version + 1
            WHERE status = 'ONLINE' AND expires_at <= #{now}
            """)
    int expirePresences(@Param("now") OffsetDateTime now);
}
