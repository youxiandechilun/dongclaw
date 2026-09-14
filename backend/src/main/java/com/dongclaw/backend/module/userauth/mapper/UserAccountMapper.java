package com.dongclaw.backend.module.userauth.mapper;

import com.dongclaw.backend.module.userauth.model.account.AgreementAcceptanceCreation;
import com.dongclaw.backend.module.userauth.model.account.DevelopmentUserCreation;
import com.dongclaw.backend.module.userauth.model.account.PhoneUserCreation;
import com.dongclaw.backend.module.userauth.model.account.UserAuthenticationRecord;
import com.dongclaw.backend.module.userauth.model.account.WechatUserCreation;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;

@Mapper
public interface UserAccountMapper {

    @Select("""
            SELECT id, public_id, phone, nickname, avatar_resource_public_id,
                   status, profile_completed, last_login_at, version
            FROM users
            WHERE phone = #{phone}
            """)
    UserAuthenticationRecord findByPhone(@Param("phone") String phone);

    @Select("""
            SELECT id, public_id, phone, nickname, avatar_resource_public_id,
                   status, profile_completed, last_login_at, version
            FROM users
            WHERE wechat_open_id = #{openId}
            """)
    UserAuthenticationRecord findByWechatOpenId(@Param("openId") String openId);

    @Select("""
            SELECT id, public_id, phone, nickname, avatar_resource_public_id,
                   status, profile_completed, last_login_at, version
            FROM users
            WHERE wechat_union_id = #{unionId}
            """)
    UserAuthenticationRecord findByWechatUnionId(@Param("unionId") String unionId);

    @Select("""
            SELECT id, public_id, phone, nickname, avatar_resource_public_id,
                   status, profile_completed, last_login_at, version
            FROM users
            WHERE id = #{id}
            """)
    UserAuthenticationRecord findById(@Param("id") long id);

    @Insert("""
            INSERT INTO users (
                public_id, email, phone, password_hash, status, profile_completed
            )
            VALUES (
                #{publicId}, NULL, #{phone}, NULL, #{status}, FALSE
            )
            """)
    int insertPhoneUser(PhoneUserCreation creation);

    @Insert("""
            INSERT INTO users (
                public_id, email, phone, password_hash, nickname,
                status, profile_completed
            ) VALUES (
                #{publicId}, NULL, #{phone}, NULL, #{nickname},
                #{status}, TRUE
            )
            ON DUPLICATE KEY UPDATE
                nickname = #{nickname},
                status = #{status},
                profile_completed = TRUE,
                version = version + 1
            """)
    int upsertDevelopmentUser(DevelopmentUserCreation creation);

    @Insert("""
            INSERT INTO users (
                public_id, email, phone, password_hash, nickname,
                wechat_open_id, wechat_union_id, status, profile_completed
            ) VALUES (
                #{publicId}, NULL, NULL, NULL, #{nickname},
                #{openId}, #{unionId}, #{status}, FALSE
            )
            """)
    int insertWechatUser(WechatUserCreation creation);

    @Update("""
            UPDATE users
            SET last_login_at = #{loggedInAt},
                last_active_at = #{loggedInAt},
                version = version + 1
            WHERE id = #{id}
              AND status = 'ACTIVE'
              AND version = #{version}
            """)
    int markLogin(
            @Param("id") long id,
            @Param("version") long version,
            @Param("loggedInAt") OffsetDateTime loggedInAt);

    @Update("""
            UPDATE users
            SET nickname = #{nickname},
                avatar_resource_public_id = #{avatarResourcePublicId},
                profile_completed = TRUE,
                version = version + 1
            WHERE id = #{id}
              AND status = 'ACTIVE'
              AND version = #{version}
            """)
    int completeProfile(
            @Param("id") long id,
            @Param("version") long version,
            @Param("nickname") String nickname,
            @Param("avatarResourcePublicId") String avatarResourcePublicId);

    @Insert("""
            INSERT INTO user_agreement_acceptances (
                public_id, user_id, document_key, document_version, accepted_at
            )
            VALUES (
                #{publicId}, #{userId}, #{documentKey}, #{documentVersion}, #{acceptedAt}
            )
            ON DUPLICATE KEY UPDATE accepted_at = accepted_at
            """)
    int insertAgreementAcceptance(AgreementAcceptanceCreation creation);
}
