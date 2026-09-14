package com.dongclaw.backend.module.message.mapper;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.module.message.mapper.provider.MessageConfigurationSqlProvider;
import com.dongclaw.backend.module.message.model.configuration.MessageConfigurationCreation;
import com.dongclaw.backend.module.message.model.configuration.MessageConfigurationRecord;
import com.dongclaw.backend.module.message.model.configuration.MessageConfigurationUpdate;
import com.dongclaw.backend.module.message.model.enums.MessageConfigurationStatus;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.SelectProvider;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface MessageConfigurationMapper {

    @SelectProvider(type = MessageConfigurationSqlProvider.class, method = "page")
    List<MessageConfigurationRecord> page(PageQuery query);

    @Select("SELECT COUNT(*) FROM message_provider_configurations")
    long count();

    @SelectProvider(type = MessageConfigurationSqlProvider.class, method = "findByPublicId")
    MessageConfigurationRecord findByPublicId(@Param("publicId") String publicId);

    @SelectProvider(type = MessageConfigurationSqlProvider.class, method = "findActiveForUpdate")
    MessageConfigurationRecord findActiveForUpdate();

    @SelectProvider(type = MessageConfigurationSqlProvider.class, method = "findActive")
    MessageConfigurationRecord findActive();

    @Select("""
            SELECT COALESCE(MAX(configuration_version), 0)
            FROM message_provider_configurations
            WHERE provider_id = #{providerId}
            """)
    long maxConfigurationVersion(@Param("providerId") long providerId);

    @Insert("""
            INSERT INTO message_provider_configurations (
                public_id, provider_id, configuration_version, status,
                access_key_id, credential_public_id, sms_signature,
                login_template_code, bind_phone_template_code, security_alert_template_code,
                test_phone_number, test_phone_masked, test_phone_hash,
                verification_code_length, verification_expires_seconds, resend_after_seconds,
                phone_hourly_limit, phone_daily_limit, ip_hourly_limit, ip_daily_limit,
                max_verification_failures, verification_lock_seconds,
                unit_cost_micros_yuan, created_by
            )
            VALUES (
                #{publicId}, #{providerId}, #{configurationVersion}, #{status},
                #{accessKeyId}, #{credentialPublicId}, #{smsSignature},
                #{loginTemplateCode}, #{bindPhoneTemplateCode}, #{securityAlertTemplateCode},
                #{testPhoneNumber}, #{testPhoneMasked}, #{testPhoneHash},
                #{verificationPolicy.codeLength}, #{verificationPolicy.expiresSeconds},
                #{verificationPolicy.resendAfterSeconds}, #{verificationPolicy.phoneHourlyLimit},
                #{verificationPolicy.phoneDailyLimit}, #{verificationPolicy.ipHourlyLimit},
                #{verificationPolicy.ipDailyLimit}, #{verificationPolicy.maxFailures},
                #{verificationPolicy.lockSeconds}, #{unitCostMicrosYuan}, #{createdBy}
            )
            """)
    int insert(MessageConfigurationCreation creation);

    @Update("""
            UPDATE message_provider_configurations
            SET access_key_id = #{accessKeyId},
                credential_public_id = #{credentialPublicId},
                sms_signature = #{smsSignature},
                login_template_code = #{loginTemplateCode},
                bind_phone_template_code = #{bindPhoneTemplateCode},
                security_alert_template_code = #{securityAlertTemplateCode},
                test_phone_number = #{testPhoneNumber},
                test_phone_masked = #{testPhoneMasked},
                test_phone_hash = #{testPhoneHash},
                verification_code_length = #{verificationPolicy.codeLength},
                verification_expires_seconds = #{verificationPolicy.expiresSeconds},
                resend_after_seconds = #{verificationPolicy.resendAfterSeconds},
                phone_hourly_limit = #{verificationPolicy.phoneHourlyLimit},
                phone_daily_limit = #{verificationPolicy.phoneDailyLimit},
                ip_hourly_limit = #{verificationPolicy.ipHourlyLimit},
                ip_daily_limit = #{verificationPolicy.ipDailyLimit},
                max_verification_failures = #{verificationPolicy.maxFailures},
                verification_lock_seconds = #{verificationPolicy.lockSeconds},
                unit_cost_micros_yuan = #{unitCostMicrosYuan},
                last_validation_code = NULL,
                last_validation_message = NULL,
                last_validated_at = NULL,
                version = version + 1
            WHERE id = #{id}
              AND status = 'DRAFT'
              AND version = #{version}
            """)
    int updateDraft(MessageConfigurationUpdate update);

    @Update("""
            UPDATE message_provider_configurations
            SET status = #{targetStatus},
                version = version + 1
            WHERE id = #{id}
              AND status = #{expectedStatus}
              AND version = #{version}
            """)
    int updateStatus(
            @Param("id") long id,
            @Param("expectedStatus") MessageConfigurationStatus expectedStatus,
            @Param("targetStatus") MessageConfigurationStatus targetStatus,
            @Param("version") long version);

    @Update("""
            UPDATE message_provider_configurations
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
            @Param("status") MessageConfigurationStatus status,
            @Param("code") String code,
            @Param("message") String message,
            @Param("validatedAt") OffsetDateTime validatedAt);

    @Update("""
            UPDATE message_provider_configurations
            SET status = 'DISABLED',
                disabled_at = #{disabledAt},
                version = version + 1
            WHERE provider_id = #{providerId}
              AND status = 'ACTIVE'
              AND id <> #{exceptId}
            """)
    int disableOtherActive(
            @Param("providerId") long providerId,
            @Param("exceptId") long exceptId,
            @Param("disabledAt") OffsetDateTime disabledAt);

    @Update("""
            UPDATE message_provider_configurations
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

    @Update("""
            UPDATE message_provider_configurations
            SET status = 'DISABLED',
                disabled_at = #{disabledAt},
                version = version + 1
            WHERE id = #{id}
              AND status = 'ACTIVE'
              AND version = #{version}
            """)
    int disable(
            @Param("id") long id,
            @Param("version") long version,
            @Param("disabledAt") OffsetDateTime disabledAt);
}
