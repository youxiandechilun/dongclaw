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

@Mapper
public interface ChannelCallbackMapper {

    @Select(AdminChannelSqlProvider.FIELDS
            + " WHERE channel.public_id = #{channelPublicId} AND version.status = 'ACTIVE'")
    ChannelRecords.Configuration findActiveChannel(
            @Param("channelPublicId") String channelPublicId);

    @Insert("""
            INSERT IGNORE INTO chat_channel_events (
                public_id, channel_id, platform_event_id_hash, event_type, occurred_at
            ) VALUES (
                #{publicId}, #{channelId}, #{platformEventIdHash}, #{eventType}, #{occurredAt}
            )
            """)
    int insertEvent(ChannelCommands.CreateEvent event);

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
            WHERE session.channel_id = #{channelId} AND session.token_hash = #{tokenHash}
            FOR UPDATE
            """)
    ChannelRecords.BindingSession findSessionForUpdate(
            @Param("channelId") long channelId, @Param("tokenHash") String tokenHash);

    @Update("""
            UPDATE chat_binding_sessions
            SET status = 'WAITING_CONFIRMATION', platform_identity_hash = #{identityHash},
                masked_nickname = #{maskedNickname}, masked_account_tail = #{maskedAccountTail},
                platform_avatar_url = #{avatarUrl}, scanned_at = #{now}, version = version + 1
            WHERE id = #{id} AND status = 'WAITING_SCAN'
              AND expires_at > #{now} AND version = #{version}
            """)
    int markWaitingConfirmation(
            @Param("id") long id, @Param("version") long version,
            @Param("identityHash") String identityHash,
            @Param("maskedNickname") String maskedNickname,
            @Param("maskedAccountTail") String maskedAccountTail,
            @Param("avatarUrl") String avatarUrl,
            @Param("now") OffsetDateTime now);

    @Update("""
            UPDATE chat_binding_sessions
            SET status = 'EXPIRED', failure_code = 'CHAT_BINDING_QR_EXPIRED',
                completed_at = #{now}, version = version + 1
            WHERE id = #{id} AND status IN ('WAITING_SCAN', 'SCANNED', 'WAITING_CONFIRMATION')
            """)
    int expireSession(@Param("id") long id, @Param("now") OffsetDateTime now);

    @Update("""
            UPDATE chat_channel_events
            SET processing_status = #{status}, result_code = #{resultCode},
                completed_at = #{now}
            WHERE channel_id = #{channelId} AND platform_event_id_hash = #{eventHash}
              AND processing_status = 'PROCESSING'
            """)
    int completeEvent(
            @Param("channelId") long channelId, @Param("eventHash") String eventHash,
            @Param("status") String status, @Param("resultCode") String resultCode,
            @Param("now") OffsetDateTime now);
}
