package com.dongclaw.backend.module.payment.mapper;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.module.payment.mapper.provider.PaymentConfigurationSqlProvider;
import com.dongclaw.backend.module.payment.model.configuration.PaymentChannelCode;
import com.dongclaw.backend.module.payment.model.configuration.PaymentChannelRecord;
import com.dongclaw.backend.module.payment.model.configuration.PaymentConfigurationCreation;
import com.dongclaw.backend.module.payment.model.configuration.PaymentConfigurationRecord;
import com.dongclaw.backend.module.payment.model.configuration.PaymentConfigurationStatus;
import com.dongclaw.backend.module.payment.model.configuration.PaymentConfigurationUpdate;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.SelectProvider;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface PaymentConfigurationMapper {

    @Insert("""
            INSERT IGNORE INTO payment_channels (public_id, channel_code, channel_name)
            VALUES (#{publicId}, #{channelCode}, #{channelName})
            """)
    int insertChannel(
            @Param("publicId") String publicId,
            @Param("channelCode") PaymentChannelCode channelCode,
            @Param("channelName") String channelName);

    @Select("""
            SELECT id, public_id, channel_code, channel_name
            FROM payment_channels
            WHERE channel_code = #{channelCode}
            """)
    PaymentChannelRecord findChannelByCode(@Param("channelCode") PaymentChannelCode channelCode);

    @Select("SELECT COUNT(*) FROM payment_channel_configurations")
    long count();

    @SelectProvider(type = PaymentConfigurationSqlProvider.class, method = "page")
    List<PaymentConfigurationRecord> page(PageQuery query);

    @SelectProvider(type = PaymentConfigurationSqlProvider.class, method = "findByPublicId")
    PaymentConfigurationRecord findByPublicId(@Param("publicId") String publicId);

    @SelectProvider(type = PaymentConfigurationSqlProvider.class, method = "findById")
    PaymentConfigurationRecord findById(@Param("id") long id);

    @SelectProvider(type = PaymentConfigurationSqlProvider.class, method = "findActiveByChannelCode")
    PaymentConfigurationRecord findActiveByChannelCode(
            @Param("channelCode") PaymentChannelCode channelCode);

    @Select(PaymentConfigurationSqlProvider.SELECT_FIELDS
            + " WHERE pc.public_id = #{channelPublicId} AND c.status = 'ACTIVE'"
            + " ORDER BY c.configuration_version DESC LIMIT 1")
    PaymentConfigurationRecord findActiveByChannelPublicId(
            @Param("channelPublicId") String channelPublicId);

    @Select(PaymentConfigurationSqlProvider.SELECT_FIELDS
            + " WHERE c.status = 'ACTIVE' ORDER BY pc.channel_code ASC")
    List<PaymentConfigurationRecord> findAllActive();

    @Select("""
            SELECT COALESCE(MAX(configuration_version), 0)
            FROM payment_channel_configurations
            WHERE channel_id = #{channelId}
            FOR UPDATE
            """)
    long maxVersionForUpdate(@Param("channelId") long channelId);

    @Insert("""
            INSERT INTO payment_channel_configurations (
                public_id, channel_id, configuration_version, status, environment,
                app_id, merchant_id, merchant_serial_number,
                private_key_credential_public_id, api_secret_credential_public_id,
                provider_public_key, notify_uri, create_order_enabled, refund_enabled,
                certificate_expires_at, created_by
            ) VALUES (
                #{publicId}, #{channelId}, #{configurationVersion}, #{status}, #{environment},
                #{appId}, #{merchantId}, #{merchantSerialNumber},
                #{privateKeyCredentialPublicId}, #{apiSecretCredentialPublicId},
                #{providerPublicKey}, #{notifyUri}, #{createOrderEnabled}, #{refundEnabled},
                #{certificateExpiresAt}, #{createdBy}
            )
            """)
    int insert(PaymentConfigurationCreation creation);

    @Update("""
            UPDATE payment_channel_configurations
            SET environment = #{environment}, app_id = #{appId}, merchant_id = #{merchantId},
                merchant_serial_number = #{merchantSerialNumber},
                private_key_credential_public_id = #{privateKeyCredentialPublicId},
                api_secret_credential_public_id = #{apiSecretCredentialPublicId},
                provider_public_key = #{providerPublicKey}, notify_uri = #{notifyUri},
                create_order_enabled = #{createOrderEnabled}, refund_enabled = #{refundEnabled},
                certificate_expires_at = #{certificateExpiresAt},
                last_validation_code = NULL, last_validation_message = NULL,
                last_validated_at = NULL, version = version + 1
            WHERE id = #{id} AND status = 'DRAFT' AND version = #{version}
            """)
    int updateDraft(PaymentConfigurationUpdate update);

    @Update("""
            UPDATE payment_channel_configurations
            SET status = #{targetStatus}, version = version + 1
            WHERE id = #{id} AND status = #{expectedStatus} AND version = #{version}
            """)
    int updateStatus(
            @Param("id") long id,
            @Param("expectedStatus") PaymentConfigurationStatus expectedStatus,
            @Param("targetStatus") PaymentConfigurationStatus targetStatus,
            @Param("version") long version);

    @Update("""
            UPDATE payment_channel_configurations
            SET status = #{status}, last_validation_code = #{code},
                last_validation_message = #{message}, last_validated_at = #{validatedAt},
                version = version + 1
            WHERE id = #{id} AND status = 'VALIDATING'
            """)
    int completeValidation(
            @Param("id") long id,
            @Param("status") PaymentConfigurationStatus status,
            @Param("code") String code,
            @Param("message") String message,
            @Param("validatedAt") OffsetDateTime validatedAt);

    @Update("""
            UPDATE payment_channel_configurations
            SET status = 'DISABLED', disabled_at = #{disabledAt}, version = version + 1
            WHERE channel_id = #{channelId} AND status = 'ACTIVE' AND id <> #{exceptId}
            """)
    int disableOtherActive(
            @Param("channelId") long channelId,
            @Param("exceptId") long exceptId,
            @Param("disabledAt") OffsetDateTime disabledAt);

    @Update("""
            UPDATE payment_channel_configurations
            SET status = 'ACTIVE', published_at = #{publishedAt}, disabled_at = NULL,
                version = version + 1
            WHERE id = #{id} AND status = 'READY_TO_PUBLISH' AND version = #{version}
            """)
    int publish(
            @Param("id") long id,
            @Param("version") long version,
            @Param("publishedAt") OffsetDateTime publishedAt);

    @Update("""
            UPDATE payment_channel_configurations
            SET status = 'DISABLED', disabled_at = #{disabledAt}, version = version + 1
            WHERE id = #{id} AND status = 'ACTIVE' AND version = #{version}
            """)
    int disable(
            @Param("id") long id,
            @Param("version") long version,
            @Param("disabledAt") OffsetDateTime disabledAt);

    @Update("""
            UPDATE payment_channel_configurations
            SET last_callback_at = #{callbackAt}, last_payment_at = #{paymentAt}
            WHERE id = #{id}
            """)
    int recordSuccessfulCallback(
            @Param("id") long id,
            @Param("callbackAt") OffsetDateTime callbackAt,
            @Param("paymentAt") OffsetDateTime paymentAt);
}
