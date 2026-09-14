package com.dongclaw.backend.module.auth.mapper;

import com.dongclaw.backend.module.auth.model.enums.AdminRoleCode;
import com.dongclaw.backend.module.auth.model.record.AdminRoleCreation;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface AdminRoleMapper {

    @Select("""
            SELECT id
            FROM admin_roles
            WHERE role_code = #{roleCode}
            """)
    Long findIdByCode(@Param("roleCode") AdminRoleCode roleCode);

    @Insert("""
            INSERT INTO admin_roles (public_id, role_code, role_name, status)
            VALUES (#{publicId}, #{roleCode}, #{roleName}, #{status})
            """)
    int insert(AdminRoleCreation creation);

    @Insert("""
            INSERT INTO administrator_role_assignments (
                public_id, administrator_id, role_id
            )
            VALUES (
                #{publicId}, #{administratorId}, #{roleId}
            )
            """)
    int insertAssignment(
            @Param("publicId") String publicId,
            @Param("administratorId") long administratorId,
            @Param("roleId") long roleId);
}
