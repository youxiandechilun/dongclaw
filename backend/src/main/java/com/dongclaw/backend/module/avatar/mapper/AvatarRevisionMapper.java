package com.dongclaw.backend.module.avatar.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface AvatarRevisionMapper {

    @Select("SELECT COALESCE(MAX(id), 0) FROM avatar_library_revisions")
    long currentVersion();

    @Insert("""
            INSERT INTO avatar_library_revisions (
                resource_type, resource_public_id, changed_by
            ) VALUES (
                #{resourceType}, #{resourcePublicId}, #{administratorId}
            )
            """)
    int insert(
            @Param("resourceType") String resourceType,
            @Param("resourcePublicId") String resourcePublicId,
            @Param("administratorId") long administratorId);
}
