package com.dongclaw.backend.module.avatar.mapper;

import com.dongclaw.backend.module.avatar.model.command.AvatarSettingsUpdate;
import com.dongclaw.backend.module.avatar.model.record.AvatarUploadSettingsRecord;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface AvatarSettingsMapper {

    @Select("""
            SELECT settings.singleton_key, settings.max_file_size_bytes,
                   settings.min_width, settings.max_width,
                   settings.min_height, settings.max_height,
                   settings.max_user_uploads_per_day, settings.default_resource_id,
                   resource.public_id AS default_resource_public_id,
                   settings.version, settings.created_at, settings.updated_at
            FROM avatar_upload_settings settings
            LEFT JOIN avatar_resources resource ON resource.id = settings.default_resource_id
            WHERE settings.singleton_key = 1
            """)
    AvatarUploadSettingsRecord find();

    @Select("""
            SELECT media_type FROM avatar_allowed_media_types
            WHERE setting_key = 1 ORDER BY media_type
            """)
    List<String> findAllowedMediaTypes();

    @Insert("""
            INSERT INTO avatar_upload_settings (
                singleton_key, max_file_size_bytes, min_width, max_width,
                min_height, max_height, max_user_uploads_per_day,
                default_resource_id, updated_by, version
            ) VALUES (
                1, #{maxFileSizeBytes}, #{minWidth}, #{maxWidth},
                #{minHeight}, #{maxHeight}, #{maxUserUploadsPerDay},
                #{defaultResourceId}, #{updatedBy}, 0
            )
            """)
    int insert(AvatarSettingsUpdate update);

    @Update("""
            UPDATE avatar_upload_settings
            SET max_file_size_bytes = #{maxFileSizeBytes},
                min_width = #{minWidth}, max_width = #{maxWidth},
                min_height = #{minHeight}, max_height = #{maxHeight},
                max_user_uploads_per_day = #{maxUserUploadsPerDay},
                default_resource_id = #{defaultResourceId},
                updated_by = #{updatedBy}, version = version + 1
            WHERE singleton_key = 1 AND version = #{version}
            """)
    int update(AvatarSettingsUpdate update);

    @Delete("DELETE FROM avatar_allowed_media_types WHERE setting_key = 1")
    int deleteAllowedMediaTypes();

    @Insert("""
            INSERT INTO avatar_allowed_media_types (setting_key, media_type)
            VALUES (1, #{mediaType})
            """)
    int insertAllowedMediaType(@Param("mediaType") String mediaType);
}
