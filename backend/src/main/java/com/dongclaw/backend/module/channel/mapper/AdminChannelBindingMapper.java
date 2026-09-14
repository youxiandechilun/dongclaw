package com.dongclaw.backend.module.channel.mapper;

import com.dongclaw.backend.module.channel.model.record.ChannelRecords;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface AdminChannelBindingMapper {

    String FIELDS = """
            SELECT binding.id, binding.public_id, binding.user_id,
                   user.public_id AS user_public_id, binding.channel_id,
                   channel.public_id AS channel_public_id, channel.platform_key,
                   version.name AS channel_name, version.icon_url,
                   binding.masked_identity, binding.status, binding.risk_status,
                   binding.last_used_at, binding.created_at, binding.updated_at,
                   binding.version
            FROM chat_bindings binding
            INNER JOIN users user ON user.id = binding.user_id
            INNER JOIN chat_channels channel ON channel.id = binding.channel_id
            INNER JOIN chat_channel_versions version
                ON version.channel_id = channel.id
               AND version.configuration_version = (
                   SELECT MAX(candidate.configuration_version)
                   FROM chat_channel_versions candidate
                   WHERE candidate.channel_id = channel.id
               )
            """;

    @Select(FIELDS + " ORDER BY binding.updated_at DESC, binding.id DESC LIMIT #{limit} OFFSET #{offset}")
    List<ChannelRecords.Binding> page(
            @Param("limit") int limit, @Param("offset") int offset);

    @Select("SELECT COUNT(*) FROM chat_bindings")
    long count();

    @Select(FIELDS + " WHERE binding.public_id = #{publicId}")
    ChannelRecords.Binding find(@Param("publicId") String publicId);

    @Update("""
            UPDATE chat_bindings
            SET status = 'REVOKED', risk_status = 'BLOCKED', revoked_at = #{now},
                revoked_by_type = 'ADMIN', revoked_reason = #{reason}, version = version + 1
            WHERE id = #{id} AND status = 'ACTIVE' AND version = #{version}
            """)
    int revoke(
            @Param("id") long id, @Param("version") long version,
            @Param("reason") String reason,
            @Param("now") OffsetDateTime now);
}
