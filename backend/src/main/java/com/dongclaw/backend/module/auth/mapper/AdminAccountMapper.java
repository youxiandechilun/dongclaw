package com.dongclaw.backend.module.auth.mapper;

import com.dongclaw.backend.module.auth.model.record.AdminAccountCreation;
import com.dongclaw.backend.module.auth.model.record.AdminAccountRecord;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;

@Mapper
public interface AdminAccountMapper {

    @Select("""
            SELECT COUNT(*)
            FROM administrators
            """)
    long countAll();

    @Select("""
            SELECT id, public_id, username, password_hash, display_name, status,
                   failed_login_count, locked_until, last_login_at, version
            FROM administrators
            WHERE username = #{username}
            """)
    AdminAccountRecord findByUsername(@Param("username") String username);

    @Select("""
            SELECT id, public_id, username, password_hash, display_name, status,
                   failed_login_count, locked_until, last_login_at, version
            FROM administrators
            WHERE id = #{id}
            """)
    AdminAccountRecord findById(@Param("id") long id);

    @Insert("""
            INSERT INTO administrators (
                public_id, username, password_hash, display_name, status
            )
            VALUES (
                #{publicId}, #{username}, #{passwordHash}, #{displayName}, #{status}
            )
            """)
    int insert(AdminAccountCreation creation);

    @Update("""
            UPDATE administrators
            SET failed_login_count = failed_login_count + 1
            WHERE id = #{id}
            """)
    int incrementFailedLoginCount(@Param("id") long id);

    @Update("""
            UPDATE administrators
            SET locked_until = #{lockedUntil}
            WHERE id = #{id}
            """)
    int updateLockedUntil(@Param("id") long id, @Param("lockedUntil") OffsetDateTime lockedUntil);

    @Update("""
            UPDATE administrators
            SET failed_login_count = 0,
                locked_until = NULL,
                last_login_at = #{loginAt},
                version = version + 1
            WHERE id = #{id}
            """)
    int markLoginSucceeded(@Param("id") long id, @Param("loginAt") OffsetDateTime loginAt);

    @Update("""
            UPDATE administrators
            SET password_hash = #{passwordHash},
                failed_login_count = 0,
                locked_until = NULL,
                version = version + 1
            WHERE username = #{username}
            """)
    int resetPassword(
            @Param("username") String username,
            @Param("passwordHash") String passwordHash);
}
