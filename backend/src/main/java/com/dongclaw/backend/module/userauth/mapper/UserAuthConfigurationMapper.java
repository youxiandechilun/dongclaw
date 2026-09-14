package com.dongclaw.backend.module.userauth.mapper;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.module.userauth.mapper.provider.UserAuthConfigurationSqlProvider;
import com.dongclaw.backend.module.userauth.model.configuration.UserAuthConfigurationCreation;
import com.dongclaw.backend.module.userauth.model.configuration.UserAuthConfigurationRecord;
import com.dongclaw.backend.module.userauth.model.configuration.UserAuthConfigurationUpdate;
import com.dongclaw.backend.module.userauth.model.enums.UserAuthConfigurationStatus;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.SelectProvider;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface UserAuthConfigurationMapper {

    @SelectProvider(type = UserAuthConfigurationSqlProvider.class, method = "page")
    List<UserAuthConfigurationRecord> page(PageQuery query);

    @Select("SELECT COUNT(*) FROM user_auth_configurations")
    long count();

    @SelectProvider(type = UserAuthConfigurationSqlProvider.class, method = "findByPublicId")
    UserAuthConfigurationRecord findByPublicId(@Param("publicId") String publicId);

    @SelectProvider(type = UserAuthConfigurationSqlProvider.class, method = "findById")
    UserAuthConfigurationRecord findById(@Param("id") long id);

    @SelectProvider(type = UserAuthConfigurationSqlProvider.class, method = "findActive")
    UserAuthConfigurationRecord findActive();

    @Select("SELECT COALESCE(MAX(configuration_version), 0) FROM user_auth_configurations FOR UPDATE")
    long maxConfigurationVersionForUpdate();

    @Insert("""
            INSERT INTO user_auth_configurations (
                public_id, configuration_version, status,
                registration_enabled, login_enabled, sms_enabled, wechat_enabled,
                default_method, allow_method_switch, auto_register_phone, auto_register_wechat,
                wechat_app_id, wechat_credential_public_id, wechat_callback_uri,
                access_token_seconds, refresh_token_seconds, max_active_sessions,
                inactive_session_seconds, created_by
            )
            VALUES (
                #{publicId}, #{configurationVersion}, #{status},
                #{registrationEnabled}, #{loginEnabled}, #{smsEnabled}, #{wechatEnabled},
                #{defaultMethod}, #{allowMethodSwitch}, #{autoRegisterPhone}, #{autoRegisterWechat},
                #{wechatAppId}, #{wechatCredentialPublicId}, #{wechatCallbackUri},
                #{accessTokenSeconds}, #{refreshTokenSeconds}, #{maxActiveSessions},
                #{inactiveSessionSeconds}, #{createdBy}
            )
            """)
    int insert(UserAuthConfigurationCreation creation);

    @Update("""
            UPDATE user_auth_configurations
            SET registration_enabled = #{registrationEnabled},
                login_enabled = #{loginEnabled},
                sms_enabled = #{smsEnabled},
                wechat_enabled = #{wechatEnabled},
                default_method = #{defaultMethod},
                allow_method_switch = #{allowMethodSwitch},
                auto_register_phone = #{autoRegisterPhone},
                auto_register_wechat = #{autoRegisterWechat},
                wechat_app_id = #{wechatAppId},
                wechat_credential_public_id = #{wechatCredentialPublicId},
                wechat_callback_uri = #{wechatCallbackUri},
                access_token_seconds = #{accessTokenSeconds},
                refresh_token_seconds = #{refreshTokenSeconds},
                max_active_sessions = #{maxActiveSessions},
                inactive_session_seconds = #{inactiveSessionSeconds},
                last_validation_code = NULL,
                last_validation_message = NULL,
                last_validated_at = NULL,
                version = version + 1
            WHERE id = #{id}
              AND status = 'DRAFT'
              AND version = #{version}
            """)
    int updateDraft(UserAuthConfigurationUpdate update);

    @Update("""
            UPDATE user_auth_configurations
            SET status = #{targetStatus},
                version = version + 1
            WHERE id = #{id}
              AND status = #{expectedStatus}
              AND version = #{version}
            """)
    int updateStatus(
            @Param("id") long id,
            @Param("expectedStatus") UserAuthConfigurationStatus expectedStatus,
            @Param("targetStatus") UserAuthConfigurationStatus targetStatus,
            @Param("version") long version);

    @Update("""
            UPDATE user_auth_configurations
            SET status = #{status},
                last_validation_code = #{code},
                last_validation_message = #{message},
                last_validated_at = #{validatedAt},
                version = version + 1
            WHERE id = #{id}
              AND status = 'VALIDATING'
            """)
    int completeValidation(
            @Param("id") long id,
            @Param("status") UserAuthConfigurationStatus status,
            @Param("code") String code,
            @Param("message") String message,
            @Param("validatedAt") OffsetDateTime validatedAt);

    @Update("""
            UPDATE user_auth_configurations
            SET status = 'DISABLED',
                disabled_at = #{disabledAt},
                version = version + 1
            WHERE status = 'ACTIVE'
              AND id <> #{exceptId}
            """)
    int disableOtherActive(
            @Param("exceptId") long exceptId,
            @Param("disabledAt") OffsetDateTime disabledAt);

    @Update("""
            UPDATE user_auth_configurations
            SET status = 'ACTIVE',
                published_at = #{publishedAt},
                disabled_at = NULL,
                version = version + 1
            WHERE id = #{id}
              AND status = 'READY_TO_PUBLISH'
              AND version = #{version}
            """)
    int publish(
            @Param("id") long id,
            @Param("version") long version,
            @Param("publishedAt") OffsetDateTime publishedAt);
}
