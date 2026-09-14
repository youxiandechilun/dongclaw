package com.dongclaw.backend.module.channel.mapper;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.module.channel.mapper.provider.AdminChannelSqlProvider;
import com.dongclaw.backend.module.channel.model.ChannelEnums;
import com.dongclaw.backend.module.channel.model.command.ChannelCommands;
import com.dongclaw.backend.module.channel.model.record.ChannelRecords;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.SelectProvider;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface AdminChannelMapper {

    @Select("SELECT id, public_id, platform_key FROM chat_channels WHERE platform_key = #{platformKey}")
    ChannelRecords.Identity findChannelByPlatform(
            @Param("platformKey") ChannelEnums.PlatformKey platformKey);

    @Select("SELECT id, public_id, platform_key FROM chat_channels WHERE public_id = #{publicId}")
    ChannelRecords.Identity findChannel(@Param("publicId") String publicId);

    @Insert("""
            INSERT INTO chat_channels (public_id, platform_key, created_by)
            VALUES (#{publicId}, #{platformKey}, #{createdBy})
            """)
    int insertChannel(ChannelCommands.CreateChannel creation);

    @Select("SELECT COALESCE(MAX(configuration_version), 0) FROM chat_channel_versions WHERE channel_id = #{channelId}")
    long maximumVersion(@Param("channelId") long channelId);

    @Select("SELECT id FROM security_credentials WHERE public_id = #{publicId} AND purpose = 'CHAT_CHANNEL_SECRET' AND status = 'ACTIVE'")
    Long findCredentialId(@Param("publicId") String publicId);

    @Insert("""
            INSERT INTO chat_channel_versions (
                public_id, channel_id, configuration_version, name, environment,
                icon_url, external_identifier, credential_id, gateway_base_url,
                callback_path, allow_private_chat, allow_group_chat,
                rate_limit_per_minute, created_by
            ) VALUES (
                #{publicId}, #{channelId}, #{configurationVersion}, #{name}, #{environment},
                #{iconUrl}, #{externalIdentifier}, #{credentialId}, #{gatewayBaseUrl},
                #{callbackPath}, #{allowPrivateChat}, #{allowGroupChat},
                #{rateLimitPerMinute}, #{createdBy}
            )
            """)
    int insertVersion(ChannelCommands.CreateVersion creation);

    @Select("SELECT id FROM chat_channel_versions WHERE public_id = #{publicId}")
    Long findVersionId(@Param("publicId") String publicId);

    @Insert("""
            INSERT INTO chat_channel_permissions (
                channel_version_id, permission_key, permission_label
            ) VALUES (#{versionId}, #{key}, #{label})
            """)
    int insertPermission(
            @Param("versionId") long versionId,
            @Param("key") String key,
            @Param("label") String label);

    @Update("""
            UPDATE chat_channel_versions
            SET name = #{name}, environment = #{environment}, icon_url = #{iconUrl},
                external_identifier = #{externalIdentifier}, credential_id = #{credentialId},
                gateway_base_url = #{gatewayBaseUrl}, callback_path = #{callbackPath},
                allow_private_chat = #{allowPrivateChat}, allow_group_chat = #{allowGroupChat},
                rate_limit_per_minute = #{rateLimitPerMinute},
                validation_status = 'NOT_VALIDATED', validation_error_code = NULL,
                last_validated_at = NULL, version = version + 1
            WHERE id = #{id} AND status IN ('DRAFT', 'ERROR') AND version = #{version}
            """)
    int updateVersion(ChannelCommands.UpdateVersion update);

    @org.apache.ibatis.annotations.Delete(
            "DELETE FROM chat_channel_permissions WHERE channel_version_id = #{versionId}")
    int deletePermissions(@Param("versionId") long versionId);

    @Select("""
            SELECT permission_key AS `key`, permission_label AS label
            FROM chat_channel_permissions WHERE channel_version_id = #{versionId}
            ORDER BY permission_key
            """)
    List<ChannelRecords.Permission> listPermissions(@Param("versionId") long versionId);

    @SelectProvider(type = AdminChannelSqlProvider.class, method = "page")
    List<ChannelRecords.Configuration> page(PageQuery query);

    @SelectProvider(type = AdminChannelSqlProvider.class, method = "count")
    long count(PageQuery query);

    @Select(AdminChannelSqlProvider.FIELDS + " WHERE version.public_id = #{publicId}")
    ChannelRecords.Configuration findVersion(@Param("publicId") String publicId);

    @Select(AdminChannelSqlProvider.FIELDS + " WHERE channel.public_id = #{channelPublicId} ORDER BY version.configuration_version DESC LIMIT 1")
    ChannelRecords.Configuration findLatest(@Param("channelPublicId") String channelPublicId);

    @Select(AdminChannelSqlProvider.FIELDS + " WHERE channel.public_id = #{channelPublicId} ORDER BY version.configuration_version DESC LIMIT 1 FOR UPDATE")
    ChannelRecords.Configuration findLatestForUpdate(
            @Param("channelPublicId") String channelPublicId);

    @Update("""
            UPDATE chat_channel_versions
            SET status = 'VALIDATING', validation_status = 'VALIDATING',
                validation_error_code = NULL, version = version + 1
            WHERE id = #{id} AND status IN ('DRAFT', 'ERROR') AND version = #{version}
            """)
    int startValidation(@Param("id") long id, @Param("version") long version);

    @Update("""
            UPDATE chat_channel_versions
            SET status = CASE WHEN #{passed} THEN 'READY_TO_PUBLISH' ELSE 'ERROR' END,
                validation_status = CASE WHEN #{passed} THEN 'PASSED' ELSE 'FAILED' END,
                validation_error_code = #{errorCode}, last_validated_at = #{now},
                version = version + 1
            WHERE id = #{id} AND status = 'VALIDATING'
            """)
    int finishValidation(
            @Param("id") long id, @Param("passed") boolean passed,
            @Param("errorCode") String errorCode, @Param("now") OffsetDateTime now);

    @Update("""
            UPDATE chat_channel_versions
            SET status = 'HISTORICAL', version = version + 1
            WHERE channel_id = #{channelId} AND status = 'ACTIVE'
            """)
    int archiveActive(@Param("channelId") long channelId);

    @Update("""
            UPDATE chat_channel_versions
            SET status = 'ACTIVE', published_at = #{now}, version = version + 1
            WHERE id = #{id} AND status = 'READY_TO_PUBLISH'
              AND validation_status = 'PASSED' AND version = #{version}
            """)
    int publish(
            @Param("id") long id, @Param("version") long version,
            @Param("now") OffsetDateTime now);

    @Update("""
            UPDATE chat_channel_versions
            SET status = 'DISABLED', disabled_at = #{now}, version = version + 1
            WHERE id = #{id} AND status = 'ACTIVE' AND version = #{version}
            """)
    int disable(
            @Param("id") long id, @Param("version") long version,
            @Param("now") OffsetDateTime now);

    @Select("""
            SELECT MAX(CASE WHEN event_type IN ('MESSAGE_RECEIVED', 'BINDING_SCANNED')
                            THEN occurred_at END) AS last_received_at,
                   MAX(CASE WHEN event_type IN ('MESSAGE_SENT', 'TEST_MESSAGE_SENT')
                            THEN occurred_at END) AS last_sent_at
            FROM chat_channel_events WHERE channel_id = #{channelId}
            """)
    ChannelRecords.Activity activity(@Param("channelId") long channelId);

    @Select("""
            SELECT COUNT(DISTINCT binding.user_id)
            FROM chat_bindings binding
            INNER JOIN client_presence_sessions presence ON presence.user_id = binding.user_id
            WHERE binding.channel_id = #{channelId} AND binding.status = 'ACTIVE'
              AND presence.status = 'ONLINE' AND presence.self_check_passed = TRUE
              AND presence.expires_at > #{now}
            """)
    long countOnlineClients(
            @Param("channelId") long channelId, @Param("now") OffsetDateTime now);
}
