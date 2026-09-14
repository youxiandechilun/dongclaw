package com.dongclaw.backend.module.payment.mapper;

import com.dongclaw.backend.module.payment.model.refund.PaymentRefundCreation;
import com.dongclaw.backend.module.payment.model.refund.PaymentRefundRecord;
import com.dongclaw.backend.module.payment.model.refund.PaymentRefundStatus;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;

@Mapper
public interface PaymentRefundMapper {

    String SELECT_FIELDS = """
            SELECT id, public_id, refund_number, order_id, provider_refund_id,
                   amount_fen, points_recalled, status, reason, idempotency_key_hash,
                   requested_by, provider_result_code, requested_at, completed_at,
                   failed_at, version, created_at, updated_at
            FROM payment_refunds
            """;

    @Insert("""
            INSERT IGNORE INTO payment_refunds (
                public_id, refund_number, order_id, amount_fen, points_recalled,
                status, reason, idempotency_key_hash, requested_by, requested_at
            ) VALUES (
                #{publicId}, #{refundNumber}, #{orderId}, #{amountFen}, #{pointsRecalled},
                #{status}, #{reason}, #{idempotencyKeyHash}, #{requestedBy}, #{requestedAt}
            )
            """)
    int insert(PaymentRefundCreation creation);

    @Select(SELECT_FIELDS + " WHERE idempotency_key_hash = #{hash}")
    PaymentRefundRecord findByIdempotencyHash(@Param("hash") String hash);

    @Select(SELECT_FIELDS + " WHERE public_id = #{publicId}")
    PaymentRefundRecord findByPublicId(@Param("publicId") String publicId);

    @Select(SELECT_FIELDS + " WHERE public_id = #{publicId} FOR UPDATE")
    PaymentRefundRecord findByPublicIdForUpdate(@Param("publicId") String publicId);

    @Update("""
            UPDATE payment_refunds
            SET status = #{status}, provider_refund_id = #{providerRefundId},
                provider_result_code = #{resultCode}, completed_at = #{completedAt},
                failed_at = #{failedAt}, version = version + 1
            WHERE id = #{id} AND version = #{version}
            """)
    int complete(
            @Param("id") long id,
            @Param("version") long version,
            @Param("status") PaymentRefundStatus status,
            @Param("providerRefundId") String providerRefundId,
            @Param("resultCode") String resultCode,
            @Param("completedAt") OffsetDateTime completedAt,
            @Param("failedAt") OffsetDateTime failedAt);
}
