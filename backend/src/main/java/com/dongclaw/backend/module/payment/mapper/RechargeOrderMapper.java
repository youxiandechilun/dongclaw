package com.dongclaw.backend.module.payment.mapper;

import com.dongclaw.backend.module.payment.model.order.RechargeOrderCreation;
import com.dongclaw.backend.module.payment.model.order.RechargeOrderRecord;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface RechargeOrderMapper {

    String SELECT_FIELDS = """
            SELECT ro.id, ro.public_id, ro.order_number, ro.user_id,
                   u.public_id AS user_public_id, ro.package_id,
                   rp.public_id AS package_public_id, rp.title AS package_title,
                   ro.payment_configuration_id,
                   pcc.public_id AS payment_configuration_public_id,
                   pc.public_id AS payment_channel_public_id,
                   ro.payment_channel, pc.channel_name, ro.amount_fen,
                   ro.base_points, ro.bonus_points, ro.points_amount,
                   ro.channel_order_id, ro.payment_qr_content, ro.payment_expires_at,
                   ro.status, ro.paid_at, ro.credited_at, ro.closed_at,
                   ro.failure_code, ro.invoice_issued, ro.version,
                   ro.created_at, ro.updated_at
            FROM recharge_orders ro
            INNER JOIN users u ON u.id = ro.user_id
            INNER JOIN recharge_packages rp ON rp.id = ro.package_id
            INNER JOIN payment_channel_configurations pcc ON pcc.id = ro.payment_configuration_id
            INNER JOIN payment_channels pc ON pc.id = pcc.channel_id
            """;

    @Insert("""
            INSERT IGNORE INTO recharge_orders (
                public_id, order_number, user_id, package_id, payment_configuration_id,
                amount_fen, base_points, bonus_points, points_amount, payment_channel,
                idempotency_key_hash, status
            ) VALUES (
                #{publicId}, #{orderNumber}, #{userId}, #{packageId}, #{paymentConfigurationId},
                #{amountFen}, #{basePoints}, #{bonusPoints}, #{pointsAmount}, #{paymentChannel},
                #{idempotencyKeyHash}, #{status}
            )
            """)
    int insert(RechargeOrderCreation creation);

    @Select(SELECT_FIELDS + " WHERE ro.public_id = #{publicId}")
    RechargeOrderRecord findByPublicId(@Param("publicId") String publicId);

    @Select(SELECT_FIELDS + " WHERE ro.public_id = #{publicId} FOR UPDATE")
    RechargeOrderRecord findByPublicIdForUpdate(@Param("publicId") String publicId);

    @Select(SELECT_FIELDS + " WHERE ro.id = #{id} FOR UPDATE")
    RechargeOrderRecord findByIdForUpdate(@Param("id") long id);

    @Select(SELECT_FIELDS + " WHERE ro.public_id = #{publicId} AND ro.user_id = #{userId}")
    RechargeOrderRecord findByPublicIdAndUser(
            @Param("publicId") String publicId,
            @Param("userId") long userId);

    @Select(SELECT_FIELDS
            + " WHERE ro.user_id = #{userId} AND ro.idempotency_key_hash = #{idempotencyKeyHash}")
    RechargeOrderRecord findByIdempotency(
            @Param("userId") long userId,
            @Param("idempotencyKeyHash") String idempotencyKeyHash);

    @Select(SELECT_FIELDS
            + " WHERE ro.user_id = #{userId} ORDER BY ro.created_at DESC, ro.id DESC"
            + " LIMIT #{pageSize} OFFSET #{offset}")
    List<RechargeOrderRecord> pageByUser(
            @Param("userId") long userId,
            @Param("pageSize") int pageSize,
            @Param("offset") int offset);

    @Select("SELECT COUNT(*) FROM recharge_orders WHERE user_id = #{userId}")
    long countByUser(@Param("userId") long userId);

    @Select(SELECT_FIELDS + " WHERE ro.order_number = #{orderNumber} FOR UPDATE")
    RechargeOrderRecord findByOrderNumberForUpdate(@Param("orderNumber") String orderNumber);

    @Select("""
            SELECT COUNT(*)
            FROM recharge_orders
            WHERE user_id = #{userId}
              AND package_id = #{packageId}
              AND status IN ('PAYING', 'PAID', 'CREDITED', 'REFUNDING')
            """)
    long countPurchases(
            @Param("userId") long userId,
            @Param("packageId") long packageId);

    @Update("""
            UPDATE recharge_orders
            SET status = 'PAYING', channel_order_id = #{providerOrderId},
                payment_qr_content = #{qrContent}, payment_expires_at = #{expiresAt},
                failure_code = NULL, version = version + 1
            WHERE id = #{id} AND status = 'PENDING' AND version = #{version}
            """)
    int markPaying(
            @Param("id") long id,
            @Param("version") long version,
            @Param("providerOrderId") String providerOrderId,
            @Param("qrContent") String qrContent,
            @Param("expiresAt") OffsetDateTime expiresAt);

    @Update("""
            UPDATE recharge_orders
            SET status = 'PAYMENT_FAILED', failure_code = #{failureCode}, version = version + 1
            WHERE id = #{id} AND status = 'PENDING' AND version = #{version}
            """)
    int markPaymentFailed(
            @Param("id") long id,
            @Param("version") long version,
            @Param("failureCode") String failureCode);

    @Update("""
            UPDATE recharge_orders
            SET status = 'CLOSED', closed_at = #{closedAt}, version = version + 1
            WHERE id = #{id} AND status IN ('PENDING', 'PAYING') AND version = #{version}
            """)
    int close(
            @Param("id") long id,
            @Param("version") long version,
            @Param("closedAt") OffsetDateTime closedAt);

    @Update("""
            UPDATE recharge_orders
            SET status = 'PAID', channel_order_id = #{providerOrderId}, paid_at = #{paidAt},
                failure_code = NULL, version = version + 1
            WHERE id = #{id} AND status = 'PAYING' AND version = #{version}
            """)
    int markPaid(
            @Param("id") long id,
            @Param("version") long version,
            @Param("providerOrderId") String providerOrderId,
            @Param("paidAt") OffsetDateTime paidAt);

    @Update("""
            UPDATE recharge_orders
            SET status = 'CREDITED', credited_at = #{creditedAt}, version = version + 1
            WHERE id = #{id} AND status = 'PAID' AND version = #{version}
            """)
    int markCredited(
            @Param("id") long id,
            @Param("version") long version,
            @Param("creditedAt") OffsetDateTime creditedAt);

    @Update("""
            UPDATE recharge_orders
            SET status = 'CALLBACK_ERROR', failure_code = #{failureCode}, version = version + 1
            WHERE id = #{id} AND status = 'PAYING' AND version = #{version}
            """)
    int markCallbackError(
            @Param("id") long id,
            @Param("version") long version,
            @Param("failureCode") String failureCode);

    @Update("""
            UPDATE recharge_orders SET status = 'REFUNDING', version = version + 1
            WHERE id = #{id} AND status = 'CREDITED' AND version = #{version}
            """)
    int markRefunding(@Param("id") long id, @Param("version") long version);

    @Update("""
            UPDATE recharge_orders SET status = 'REFUNDED', version = version + 1
            WHERE id = #{id} AND status = 'REFUNDING' AND version = #{version}
            """)
    int markRefunded(@Param("id") long id, @Param("version") long version);

    @Update("""
            UPDATE recharge_orders SET status = 'CREDITED', version = version + 1
            WHERE id = #{id} AND status = 'REFUNDING' AND version = #{version}
            """)
    int restoreCredited(@Param("id") long id, @Param("version") long version);

    @Update("""
            UPDATE recharge_orders SET invoice_issued = #{issued}, version = version + 1
            WHERE id = #{id} AND status = 'CREDITED' AND version = #{version}
            """)
    int updateInvoiceIssued(
            @Param("id") long id,
            @Param("version") long version,
            @Param("issued") boolean issued);
}
