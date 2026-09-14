package com.dongclaw.backend.module.payment.mapper;

import com.dongclaw.backend.module.payment.mapper.provider.InvoiceQuerySqlProvider;
import com.dongclaw.backend.module.payment.model.invoice.InvoiceIssueCreation;
import com.dongclaw.backend.module.payment.model.invoice.InvoiceRequestCreation;
import com.dongclaw.backend.module.payment.model.invoice.InvoiceRequestRecord;
import com.dongclaw.backend.module.payment.model.invoice.InvoiceStatus;
import com.dongclaw.backend.module.payment.model.request.PaymentAdminPageQuery;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.SelectProvider;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface PaymentInvoiceMapper {

    String SELECT_FIELDS = """
            SELECT ir.id, ir.public_id, ir.user_id, u.public_id AS user_public_id,
                   ir.order_id, ro.public_id AS order_public_id, ro.order_number,
                   ir.invoice_type, ir.title, ir.tax_number, ir.recipient_email,
                   ir.invoiceable_amount_fen, ir.status, ir.idempotency_key_hash,
                   ir.accepted_by, ir.accepted_at,
                   (SELECT iir.invoice_number FROM invoice_issue_records iir
                    WHERE iir.request_id = ir.id AND iir.record_type = 'ISSUE'
                    ORDER BY iir.created_at DESC, iir.id DESC LIMIT 1) AS invoice_number,
                   (SELECT iir.occurred_at FROM invoice_issue_records iir
                    WHERE iir.request_id = ir.id AND iir.record_type = 'ISSUE'
                    ORDER BY iir.created_at DESC, iir.id DESC LIMIT 1) AS issued_at,
                   CASE WHEN EXISTS (SELECT 1 FROM invoice_issue_records rev
                                     WHERE rev.request_id = ir.id AND rev.record_type = 'REVERSAL')
                        THEN 'COMPLETED' ELSE 'NOT_REVERSED' END AS reversal_status,
                   ir.version, ir.created_at, ir.updated_at
            FROM invoice_requests ir
            INNER JOIN users u ON u.id = ir.user_id
            INNER JOIN recharge_orders ro ON ro.id = ir.order_id
            """;

    @Insert("""
            INSERT IGNORE INTO invoice_requests (
                public_id, user_id, order_id, invoice_type, title, tax_number,
                recipient_email, invoiceable_amount_fen, status, idempotency_key_hash
            ) VALUES (
                #{publicId}, #{userId}, #{orderId}, #{invoiceType}, #{title}, #{taxNumber},
                #{recipientEmail}, #{invoiceableAmountFen}, #{status}, #{idempotencyKeyHash}
            )
            """)
    int insert(InvoiceRequestCreation creation);

    @Select(SELECT_FIELDS + " WHERE ir.user_id = #{userId} AND ir.idempotency_key_hash = #{hash}")
    InvoiceRequestRecord findByIdempotency(
            @Param("userId") long userId,
            @Param("hash") String hash);

    @Select(SELECT_FIELDS + " WHERE ir.order_id = #{orderId}")
    InvoiceRequestRecord findByOrderId(@Param("orderId") long orderId);

    @Select(SELECT_FIELDS + " WHERE ir.public_id = #{publicId}")
    InvoiceRequestRecord findByPublicId(@Param("publicId") String publicId);

    @Select(SELECT_FIELDS + " WHERE ir.public_id = #{publicId} FOR UPDATE")
    InvoiceRequestRecord findByPublicIdForUpdate(@Param("publicId") String publicId);

    @SelectProvider(type = InvoiceQuerySqlProvider.class, method = "page")
    List<InvoiceRequestRecord> page(PaymentAdminPageQuery query);

    @SelectProvider(type = InvoiceQuerySqlProvider.class, method = "count")
    long count(PaymentAdminPageQuery query);

    @Update("""
            UPDATE invoice_requests
            SET accepted_by = #{administratorId}, accepted_at = #{acceptedAt}, version = version + 1
            WHERE id = #{id} AND status = 'PENDING' AND accepted_by IS NULL AND version = #{version}
            """)
    int accept(
            @Param("id") long id,
            @Param("version") long version,
            @Param("administratorId") long administratorId,
            @Param("acceptedAt") OffsetDateTime acceptedAt);

    @Insert("""
            INSERT INTO invoice_issue_records (
                public_id, request_id, record_type, invoice_number,
                file_resource_public_id, operator_id, occurred_at
            ) VALUES (
                #{publicId}, #{requestId}, #{recordType}, #{invoiceNumber},
                #{fileResourcePublicId}, #{operatorId}, #{occurredAt}
            )
            """)
    int insertIssueRecord(InvoiceIssueCreation creation);

    @Update("""
            UPDATE invoice_requests SET status = #{status}, version = version + 1
            WHERE id = #{id} AND status = #{expectedStatus} AND version = #{version}
            """)
    int updateStatus(
            @Param("id") long id,
            @Param("version") long version,
            @Param("expectedStatus") InvoiceStatus expectedStatus,
            @Param("status") InvoiceStatus status);
}
