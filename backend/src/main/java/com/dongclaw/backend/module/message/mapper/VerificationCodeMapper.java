package com.dongclaw.backend.module.message.mapper;

import com.dongclaw.backend.module.message.model.enums.VerificationPurpose;
import com.dongclaw.backend.module.message.model.verification.VerificationCodeCreation;
import com.dongclaw.backend.module.message.model.verification.VerificationCodeRecord;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;

@Mapper
public interface VerificationCodeMapper {

    @Insert("""
            INSERT INTO verification_codes (
                public_id, delivery_id, configuration_id, purpose,
                recipient_hash, recipient_masked, request_ip_hash,
                code_digest, code_salt, max_failed_attempts, lock_seconds, expires_at
            )
            VALUES (
                #{publicId}, #{deliveryId}, #{configurationId}, #{purpose},
                #{recipientHash}, #{recipientMasked}, #{requestIpHash},
                #{codeDigest}, #{codeSalt}, #{maxFailedAttempts}, #{lockSeconds}, #{expiresAt}
            )
            """)
    int insert(VerificationCodeCreation creation);

    @Select("SELECT id FROM verification_codes WHERE delivery_id = #{deliveryId}")
    Long findIdByDeliveryId(@Param("deliveryId") long deliveryId);

    @Update("""
            UPDATE verification_codes
            SET consumed_at = #{consumedAt}
            WHERE recipient_hash = #{recipientHash}
              AND purpose = #{purpose}
              AND delivery_id <> #{currentDeliveryId}
              AND consumed_at IS NULL
            """)
    int consumePrevious(
            @Param("recipientHash") String recipientHash,
            @Param("purpose") VerificationPurpose purpose,
            @Param("currentDeliveryId") long currentDeliveryId,
            @Param("consumedAt") OffsetDateTime consumedAt);

    @Select("""
            SELECT COUNT(*)
            FROM verification_codes v
            INNER JOIN message_deliveries d ON d.id = v.delivery_id AND d.status = 'SENT'
            WHERE v.recipient_hash = #{recipientHash}
              AND v.created_at >= #{since}
            """)
    long countSentByRecipientSince(
            @Param("recipientHash") String recipientHash,
            @Param("since") OffsetDateTime since);

    @Select("""
            SELECT COUNT(*)
            FROM verification_codes v
            INNER JOIN message_deliveries d ON d.id = v.delivery_id AND d.status = 'SENT'
            WHERE v.request_ip_hash = #{requestIpHash}
              AND v.created_at >= #{since}
            """)
    long countSentByIpSince(
            @Param("requestIpHash") String requestIpHash,
            @Param("since") OffsetDateTime since);

    @Select("""
            SELECT MAX(v.created_at)
            FROM verification_codes v
            INNER JOIN message_deliveries d ON d.id = v.delivery_id AND d.status = 'SENT'
            WHERE v.recipient_hash = #{recipientHash}
            """)
    OffsetDateTime findLatestSentAt(@Param("recipientHash") String recipientHash);

    @Select("""
            SELECT v.id, v.public_id, v.delivery_id, v.configuration_id, v.purpose,
                   v.recipient_hash, v.recipient_masked, v.request_ip_hash,
                   v.code_digest, v.code_salt, v.max_failed_attempts, v.lock_seconds,
                   v.failed_attempts, v.locked_until, v.expires_at, v.consumed_at,
                   v.created_at, v.updated_at
            FROM verification_codes v
            INNER JOIN message_deliveries d ON d.id = v.delivery_id AND d.status = 'SENT'
            WHERE v.recipient_hash = #{recipientHash}
              AND v.purpose = #{purpose}
              AND v.consumed_at IS NULL
            ORDER BY v.created_at DESC, v.id DESC
            LIMIT 1
            FOR UPDATE
            """)
    VerificationCodeRecord findLatestUsableForUpdate(
            @Param("recipientHash") String recipientHash,
            @Param("purpose") VerificationPurpose purpose);

    @Update("""
            UPDATE verification_codes
            SET failed_attempts = failed_attempts + 1,
                locked_until = CASE
                    WHEN failed_attempts + 1 >= max_failed_attempts THEN #{lockedUntil}
                    ELSE locked_until
                END
            WHERE id = #{id}
              AND consumed_at IS NULL
            """)
    int recordFailure(
            @Param("id") long id,
            @Param("lockedUntil") OffsetDateTime lockedUntil);

    @Update("""
            UPDATE verification_codes
            SET consumed_at = #{consumedAt}
            WHERE id = #{id}
              AND consumed_at IS NULL
            """)
    int consume(
            @Param("id") long id,
            @Param("consumedAt") OffsetDateTime consumedAt);
}
