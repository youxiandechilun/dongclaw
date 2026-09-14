package com.dongclaw.backend.module.system.mapper;

import com.dongclaw.backend.module.system.model.SystemMetadataModels;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface SystemMetadataMapper {

    @Select("""
            SELECT id, public_id, setting_group, setting_key, value_text,
                   description, updated_by, version, created_at, updated_at
            FROM system_settings
            ORDER BY setting_group, setting_key
            """)
    List<SystemMetadataModels.SettingRecord> settings();

    @Select("""
            SELECT id, public_id, setting_group, setting_key, value_text,
                   description, updated_by, version, created_at, updated_at
            FROM system_settings
            WHERE setting_group = #{groupName} AND setting_key = #{settingKey}
            FOR UPDATE
            """)
    SystemMetadataModels.SettingRecord settingForUpdate(
            @Param("groupName") String group,
            @Param("settingKey") String key);

    @Insert("""
            INSERT INTO system_settings (
                public_id, setting_group, setting_key, value_text,
                description, updated_by
            ) VALUES (
                #{publicId}, #{groupName}, #{settingKey}, #{value},
                #{description}, #{administratorId}
            )
            """)
    int insertSetting(
            @Param("publicId") String publicId,
            @Param("groupName") String group,
            @Param("settingKey") String key,
            @Param("value") String value,
            @Param("description") String description,
            @Param("administratorId") long administratorId);

    @Update("""
            UPDATE system_settings
            SET value_text = #{value}, description = #{description},
                updated_by = #{administratorId}, version = version + 1
            WHERE id = #{id} AND version = #{version}
            """)
    int updateSetting(
            @Param("id") long id,
            @Param("version") long version,
            @Param("value") String value,
            @Param("description") String description,
            @Param("administratorId") long administratorId);

    @Select("""
            SELECT
                (SELECT COUNT(*) FROM user_auth_configurations WHERE status = 'ACTIVE') AS user_auth,
                (SELECT COUNT(*) FROM ai_service_connection_versions WHERE status = 'ACTIVE') AS ai_service,
                (SELECT COUNT(*) FROM payment_channel_configurations WHERE status = 'ACTIVE') AS payment,
                (SELECT COUNT(*) FROM message_provider_configurations WHERE status = 'ACTIVE') AS message,
                (SELECT COUNT(*) FROM chat_channel_versions WHERE status = 'ACTIVE') AS chat_channel,
                (SELECT COUNT(*) FROM client_releases WHERE status = 'PUBLISHED') AS client_release,
                (SELECT COUNT(*) FROM skill_versions WHERE status = 'PUBLISHED') AS skill_marketplace,
                (SELECT COUNT(*) FROM official_assistant_versions WHERE status = 'ACTIVE') AS official_assistant,
                (SELECT COUNT(*) FROM legal_documents WHERE status = 'PUBLISHED') AS legal_content
            """)
    SystemMetadataModels.CapabilityCounts capabilityCounts();
}
