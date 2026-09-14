package com.dongclaw.backend.module.avatar.mapper;

import com.dongclaw.backend.module.avatar.model.command.AvatarGroupCreation;
import com.dongclaw.backend.module.avatar.model.command.AvatarGroupUpdate;
import com.dongclaw.backend.module.avatar.model.record.AvatarGroupRecord;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface AvatarGroupMapper {

    @Select("""
            SELECT id, public_id, label, sort_order, status, version, created_at, updated_at
            FROM avatar_groups ORDER BY sort_order, id
            """)
    List<AvatarGroupRecord> listAll();

    @Select("""
            SELECT id, public_id, label, sort_order, status, version, created_at, updated_at
            FROM avatar_groups WHERE public_id = #{publicId}
            """)
    AvatarGroupRecord findByPublicId(@Param("publicId") String publicId);

    @Insert("""
            INSERT INTO avatar_groups (
                public_id, label, sort_order, status, created_by, updated_by
            ) VALUES (
                #{publicId}, #{label}, #{sortOrder}, #{status},
                #{administratorId}, #{administratorId}
            )
            """)
    int insert(AvatarGroupCreation creation);

    @Update("""
            UPDATE avatar_groups
            SET label = #{label}, sort_order = #{sortOrder}, status = #{status},
                updated_by = #{administratorId}, version = version + 1
            WHERE id = #{id} AND version = #{version}
            """)
    int update(AvatarGroupUpdate update);
}
