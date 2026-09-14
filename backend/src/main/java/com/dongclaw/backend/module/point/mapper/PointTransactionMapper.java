package com.dongclaw.backend.module.point.mapper;

import com.dongclaw.backend.module.point.model.record.PointAdjustmentRequestCreation;
import com.dongclaw.backend.module.point.model.record.PointAdjustmentRequestRecord;
import com.dongclaw.backend.module.point.model.record.PointTransactionCreation;
import com.dongclaw.backend.module.point.model.record.PointTransactionRecord;
import com.dongclaw.backend.module.point.model.request.PointTransactionPageQuery;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.SelectProvider;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface PointTransactionMapper {

    @SelectProvider(type = PointTransactionSqlProvider.class, method = "pageBy")
    List<PointTransactionRecord> pageBy(PointTransactionPageQuery query);

    @SelectProvider(type = PointTransactionSqlProvider.class, method = "countBy")
    long countBy(PointTransactionPageQuery query);

    @Select("""
            SELECT pt.id, pt.public_id, pt.account_id, u.public_id AS user_public_id,
                   pt.transaction_type, pt.points_delta, pt.balance_after,
                   pt.business_reference, pt.description, pt.source,
                   admin.public_id AS administrator_public_id,
                   pt.idempotency_key, pt.request_fingerprint, pt.created_at
            FROM point_transactions pt
            INNER JOIN point_accounts pa ON pa.id = pt.account_id
            INNER JOIN users u ON u.id = pa.user_id
            LEFT JOIN administrators admin ON admin.id = pt.administrator_id
            WHERE pt.id = #{id}
            """)
    PointTransactionRecord findById(@Param("id") long id);

    @Select("""
            SELECT pt.id, pt.public_id, pt.account_id, u.public_id AS user_public_id,
                   pt.transaction_type, pt.points_delta, pt.balance_after,
                   pt.business_reference, pt.description, pt.source,
                   admin.public_id AS administrator_public_id,
                   pt.idempotency_key, pt.request_fingerprint, pt.created_at
            FROM point_transactions pt
            INNER JOIN point_accounts pa ON pa.id = pt.account_id
            INNER JOIN users u ON u.id = pa.user_id
            LEFT JOIN administrators admin ON admin.id = pt.administrator_id
            WHERE pt.business_reference = #{businessReference}
            """)
    PointTransactionRecord findByBusinessReference(@Param("businessReference") String businessReference);

    @Insert("""
            INSERT INTO point_transactions (
                public_id, account_id, transaction_type, points_delta, balance_after,
                business_reference, description, source, administrator_id,
                idempotency_key, request_fingerprint, request_id
            )
            VALUES (
                #{publicId}, #{accountId}, #{transactionType}, #{pointsDelta}, #{balanceAfter},
                #{businessReference}, #{description}, #{source}, #{administratorId},
                #{idempotencyKey}, #{requestFingerprint}, #{requestId}
            )
            """)
    int insert(PointTransactionCreation creation);

    @Insert("""
            INSERT IGNORE INTO point_adjustment_requests (
                public_id, idempotency_key, user_id, request_fingerprint
            )
            VALUES (
                #{publicId}, #{idempotencyKey}, #{userId}, #{requestFingerprint}
            )
            """)
    int insertAdjustmentRequest(PointAdjustmentRequestCreation creation);

    @Select("""
            SELECT id, public_id, idempotency_key, user_id, request_fingerprint,
                   status, transaction_id, balance_before, account_version_after
            FROM point_adjustment_requests
            WHERE idempotency_key = #{idempotencyKey}
            """)
    PointAdjustmentRequestRecord findAdjustmentRequest(@Param("idempotencyKey") String idempotencyKey);

    @Update("""
            UPDATE point_adjustment_requests
            SET status = 'COMPLETED',
                transaction_id = #{transactionId},
                balance_before = #{balanceBefore},
                account_version_after = #{accountVersionAfter}
            WHERE id = #{id}
              AND status = 'PROCESSING'
            """)
    int completeAdjustmentRequest(
            @Param("id") long id,
            @Param("transactionId") long transactionId,
            @Param("balanceBefore") long balanceBefore,
            @Param("accountVersionAfter") long accountVersionAfter);
}
