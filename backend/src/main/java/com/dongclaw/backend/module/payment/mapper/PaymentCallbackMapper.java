package com.dongclaw.backend.module.payment.mapper;

import com.dongclaw.backend.module.payment.model.callback.PaymentCallbackCreation;
import com.dongclaw.backend.module.payment.model.callback.PaymentCallbackProcessingStatus;
import com.dongclaw.backend.module.payment.model.callback.PaymentCallbackRecord;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;

@Mapper
public interface PaymentCallbackMapper {

    String SELECT_FIELDS = """
            SELECT id, public_id, channel_id, configuration_id, order_id,
                   provider_event_id, provider_order_id, merchant_order_number,
                   event_type, amount_fen, paid_at, payload_sha256, signature_valid,
                   processing_status, processing_code, processing_message, processed_at,
                   version, created_at, updated_at
            FROM payment_callbacks
            """;

    @Insert("""
            INSERT IGNORE INTO payment_callbacks (
                public_id, channel_id, configuration_id, provider_event_id,
                provider_order_id, merchant_order_number, event_type, amount_fen,
                paid_at, payload_sha256, signature_valid, processing_status,
                processing_code, processing_message, processed_at
            ) VALUES (
                #{publicId}, #{channelId}, #{configurationId}, #{providerEventId},
                #{providerOrderId}, #{merchantOrderNumber}, #{eventType}, #{amountFen},
                #{paidAt}, #{payloadSha256}, #{signatureValid}, #{processingStatus},
                #{processingCode}, #{processingMessage}, #{processedAt}
            )
            """)
    int insert(PaymentCallbackCreation creation);

    @Select(SELECT_FIELDS
            + " WHERE channel_id = #{channelId} AND provider_event_id = #{providerEventId}")
    PaymentCallbackRecord findByProviderEvent(
            @Param("channelId") long channelId,
            @Param("providerEventId") String providerEventId);

    @Select(SELECT_FIELDS + " WHERE public_id = #{publicId}")
    PaymentCallbackRecord findByPublicId(@Param("publicId") String publicId);

    @Select(SELECT_FIELDS
            + " WHERE channel_id = #{channelId} AND provider_event_id = #{providerEventId} FOR UPDATE")
    PaymentCallbackRecord findByProviderEventForUpdate(
            @Param("channelId") long channelId,
            @Param("providerEventId") String providerEventId);

    @Update("""
            UPDATE payment_callbacks
            SET order_id = #{orderId}, processing_status = #{status},
                processing_code = #{code}, processing_message = #{message},
                processed_at = #{processedAt}, version = version + 1
            WHERE id = #{id} AND version = #{version}
            """)
    int complete(
            @Param("id") long id,
            @Param("version") long version,
            @Param("orderId") Long orderId,
            @Param("status") PaymentCallbackProcessingStatus status,
            @Param("code") String code,
            @Param("message") String message,
            @Param("processedAt") OffsetDateTime processedAt);
}
