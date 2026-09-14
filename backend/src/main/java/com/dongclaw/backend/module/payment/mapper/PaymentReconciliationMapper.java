package com.dongclaw.backend.module.payment.mapper;

import com.dongclaw.backend.module.payment.model.reconciliation.PaymentReconciliationCreation;
import com.dongclaw.backend.module.payment.model.reconciliation.PaymentReconciliationRecord;
import com.dongclaw.backend.module.payment.model.reconciliation.PaymentReconciliationStatus;
import com.dongclaw.backend.module.payment.model.reconciliation.ReconciliationOrderRecord;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface PaymentReconciliationMapper {

    String SELECT_FIELDS = """
            SELECT pr.id, pr.public_id, pr.channel_id, pc.channel_code,
                   pr.configuration_id, pcc.public_id AS configuration_public_id,
                   pr.reconciliation_date, pr.status, pr.provider_record_count,
                   pr.local_record_count, pr.mismatch_count, pr.provider_total_fen,
                   pr.local_total_fen, pr.result_code, pr.result_message,
                   pr.requested_by, pr.started_at, pr.completed_at, pr.version,
                   pr.created_at, pr.updated_at
            FROM payment_reconciliations pr
            INNER JOIN payment_channels pc ON pc.id = pr.channel_id
            INNER JOIN payment_channel_configurations pcc ON pcc.id = pr.configuration_id
            """;

    @Insert("""
            INSERT IGNORE INTO payment_reconciliations (
                public_id, channel_id, configuration_id, reconciliation_date,
                status, requested_by, started_at
            ) VALUES (
                #{publicId}, #{channelId}, #{configurationId}, #{reconciliationDate},
                #{status}, #{requestedBy}, CURRENT_TIMESTAMP(3)
            )
            """)
    int insert(PaymentReconciliationCreation creation);

    @Select(SELECT_FIELDS + " WHERE pr.public_id = #{publicId}")
    PaymentReconciliationRecord findByPublicId(@Param("publicId") String publicId);

    @Select(SELECT_FIELDS
            + " ORDER BY pr.created_at DESC, pr.id DESC LIMIT #{pageSize} OFFSET #{offset}")
    List<PaymentReconciliationRecord> page(
            @Param("pageSize") int pageSize,
            @Param("offset") int offset);

    @Select("SELECT COUNT(*) FROM payment_reconciliations")
    long count();

    @Select("""
            SELECT ro.order_number, ro.amount_fen, ro.channel_order_id AS provider_order_id
            FROM recharge_orders ro
            INNER JOIN payment_channel_configurations pcc ON pcc.id = ro.payment_configuration_id
            WHERE pcc.channel_id = #{channelId}
              AND ro.status IN ('PAID', 'CREDITED', 'REFUNDING', 'REFUNDED')
              AND ro.paid_at >= #{date}
              AND ro.paid_at < DATE_ADD(#{date}, INTERVAL 1 DAY)
            ORDER BY ro.id ASC
            """)
    List<ReconciliationOrderRecord> ordersForDate(
            @Param("channelId") long channelId,
            @Param("date") LocalDate date);

    @Update("""
            UPDATE payment_reconciliations
            SET status = #{status}, provider_record_count = #{providerCount},
                local_record_count = #{localCount}, mismatch_count = #{mismatchCount},
                provider_total_fen = #{providerTotalFen}, local_total_fen = #{localTotalFen},
                result_code = #{resultCode}, result_message = #{resultMessage},
                completed_at = #{completedAt}, version = version + 1
            WHERE public_id = #{publicId} AND status = 'RUNNING'
            """)
    int complete(
            @Param("publicId") String publicId,
            @Param("status") PaymentReconciliationStatus status,
            @Param("providerCount") long providerCount,
            @Param("localCount") long localCount,
            @Param("mismatchCount") long mismatchCount,
            @Param("providerTotalFen") long providerTotalFen,
            @Param("localTotalFen") long localTotalFen,
            @Param("resultCode") String resultCode,
            @Param("resultMessage") String resultMessage,
            @Param("completedAt") OffsetDateTime completedAt);
}
