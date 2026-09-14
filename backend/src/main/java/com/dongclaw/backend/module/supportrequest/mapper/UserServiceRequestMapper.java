package com.dongclaw.backend.module.supportrequest.mapper;

import com.dongclaw.backend.module.supportrequest.model.ServiceRequestCommands;
import com.dongclaw.backend.module.supportrequest.model.ServiceRequestEnums;
import com.dongclaw.backend.module.supportrequest.model.ServiceRequestRecords;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface UserServiceRequestMapper {

    String FIELDS = """
            SELECT request.id, request.public_id, request.user_id,
                   user.public_id AS user_public_id, request.request_type,
                   request.source, request.priority, request.status,
                   request.subject, request.description,
                   request.related_object_type, request.related_object_public_id,
                   request.deadline_at, request.submitted_at, request.accepted_by,
                   request.accepted_at, request.last_processed_at, request.resolved_by,
                   request.resolved_at, request.resolution_summary,
                   request.idempotency_key_hash, request.request_fingerprint,
                   request.version, request.created_at, request.updated_at
            FROM user_service_requests request
            INNER JOIN users user ON user.id = request.user_id
            """;

    @Insert("""
            INSERT INTO user_service_requests (
                public_id, user_id, request_type, source, priority,
                subject, description, related_object_type,
                related_object_public_id, deadline_at, submitted_at,
                idempotency_key_hash, request_fingerprint
            ) VALUES (
                #{publicId}, #{userId}, #{requestType}, #{source}, #{priority},
                #{subject}, #{description}, #{relatedObjectType},
                #{relatedObjectPublicId}, #{deadlineAt}, #{submittedAt},
                #{idempotencyKeyHash}, #{requestFingerprint}
            )
            """)
    int insert(ServiceRequestCommands.Create creation);

    @Select(FIELDS + " WHERE request.public_id = #{publicId}")
    ServiceRequestRecords.Request find(@Param("publicId") String publicId);

    @Select(FIELDS + " WHERE request.public_id = #{publicId} FOR UPDATE")
    ServiceRequestRecords.Request findForUpdate(@Param("publicId") String publicId);

    @Select(FIELDS + """
             WHERE request.user_id = #{userId}
               AND request.idempotency_key_hash = #{keyHash}
            """)
    ServiceRequestRecords.Request findByIdempotency(
            @Param("userId") long userId, @Param("keyHash") String keyHash);

    @Select(FIELDS + """
             WHERE request.user_id = #{userId}
               AND request.request_type = 'ACCOUNT_CANCELLATION'
               AND request.status IN ('SUBMITTED', 'ACCEPTED', 'PROCESSING')
             LIMIT 1
            """)
    ServiceRequestRecords.Request activeCancellation(@Param("userId") long userId);

    @Select(FIELDS + " ORDER BY request.created_at DESC, request.id DESC LIMIT #{limit} OFFSET #{offset}")
    List<ServiceRequestRecords.Request> page(
            @Param("limit") int limit, @Param("offset") int offset);

    @Select("SELECT COUNT(*) FROM user_service_requests")
    long count();

    @Select("""
            SELECT
                (SELECT COUNT(*) FROM recharge_orders
                 WHERE user_id = #{userId}
                   AND status IN ('PENDING', 'PAYING', 'PAID', 'REFUNDING', 'CALLBACK_ERROR'))
                    AS unfinished_orders,
                (SELECT COUNT(*) FROM payment_refunds refund
                 INNER JOIN recharge_orders payment_order ON payment_order.id = refund.order_id
                 WHERE payment_order.user_id = #{userId}
                   AND refund.status IN ('PREPARING', 'PROVIDER_PENDING'))
                    AS unfinished_refunds,
                (SELECT COUNT(*) FROM ai_tasks
                 WHERE user_id = #{userId}
                   AND status IN (
                       'CREATED', 'POINTS_RESERVED', 'RUNNING',
                       'WAITING_LOCAL', 'WAITING_DOWNLOAD'
                   ))
                    AS unfinished_tasks,
                (SELECT COUNT(*) FROM invoice_requests
                 WHERE user_id = #{userId} AND status = 'PENDING')
                    AS unfinished_invoices
            """)
    ServiceRequestRecords.CancellationBlockers cancellationBlockers(
            @Param("userId") long userId);

    @Update("""
            UPDATE user_service_requests
            SET status = 'ACCEPTED', accepted_by = #{administratorId},
                accepted_at = #{now}, last_processed_at = #{now}, version = version + 1
            WHERE id = #{id} AND status = 'SUBMITTED' AND version = #{version}
            """)
    int accept(
            @Param("id") long id, @Param("version") long version,
            @Param("administratorId") long administratorId,
            @Param("now") OffsetDateTime now);

    @Update("""
            UPDATE user_service_requests
            SET status = 'PROCESSING', last_processed_at = #{now}, version = version + 1
            WHERE id = #{id} AND status IN ('ACCEPTED', 'PROCESSING')
              AND version = #{version}
            """)
    int touchProcessing(
            @Param("id") long id, @Param("version") long version,
            @Param("now") OffsetDateTime now);

    @Update("""
            UPDATE user_service_requests
            SET status = #{status}, resolved_by = #{administratorId},
                resolved_at = #{now}, last_processed_at = #{now},
                resolution_summary = #{summary}, version = version + 1
            WHERE id = #{id} AND status IN ('ACCEPTED', 'PROCESSING')
              AND version = #{version}
            """)
    int resolve(
            @Param("id") long id, @Param("version") long version,
            @Param("status") ServiceRequestEnums.Status status,
            @Param("administratorId") long administratorId,
            @Param("summary") String summary,
            @Param("now") OffsetDateTime now);

    @Insert("""
            INSERT INTO user_service_request_records (
                public_id, request_id, administrator_id, record_type, content
            ) VALUES (
                #{publicId}, #{requestId}, #{administratorId}, #{recordType}, #{content}
            )
            """)
    int insertRecord(
            @Param("publicId") String publicId, @Param("requestId") long requestId,
            @Param("administratorId") long administratorId,
            @Param("recordType") ServiceRequestEnums.RecordType recordType,
            @Param("content") String content);

    @Select("""
            SELECT record.public_id, record.record_type, record.content,
                   administrator.public_id AS administrator_public_id,
                   administrator.display_name AS administrator_name,
                   record.created_at
            FROM user_service_request_records record
            INNER JOIN administrators administrator
                ON administrator.id = record.administrator_id
            WHERE record.request_id = #{requestId}
            ORDER BY record.created_at, record.id
            """)
    List<ServiceRequestRecords.ProcessingRecord> records(@Param("requestId") long requestId);

    @Update("""
            UPDATE users
            SET email = NULL, phone = NULL, password_hash = NULL, nickname = NULL,
                avatar_resource_public_id = NULL, wechat_open_id = NULL,
                wechat_union_id = NULL, status = 'CLOSED',
                status_reason = '用户注销申请已完成', status_changed_by = #{administratorId},
                status_changed_at = #{now}, version = version + 1
            WHERE id = #{userId} AND status <> 'CLOSED'
            """)
    int closeUser(
            @Param("userId") long userId,
            @Param("administratorId") long administratorId,
            @Param("now") OffsetDateTime now);

    @Update("""
            UPDATE user_sessions SET revoked_at = #{now}, version = version + 1
            WHERE user_id = #{userId} AND revoked_at IS NULL
            """)
    int revokeSessions(@Param("userId") long userId, @Param("now") OffsetDateTime now);

    @Update("""
            UPDATE device_bindings
            SET status = 'UNBOUND', unbound_at = #{now}, version = version + 1
            WHERE user_id = #{userId} AND status IN ('ACTIVE', 'FROZEN')
            """)
    int unbindDevices(@Param("userId") long userId, @Param("now") OffsetDateTime now);

    @Update("""
            UPDATE chat_bindings
            SET status = 'REVOKED', revoked_at = #{now},
                revoked_by_type = 'ADMIN', version = version + 1
            WHERE user_id = #{userId} AND status = 'ACTIVE'
            """)
    int revokeChatBindings(@Param("userId") long userId, @Param("now") OffsetDateTime now);

    @Update("""
            UPDATE client_presence_sessions
            SET status = 'OFFLINE', disconnected_at = #{now}, version = version + 1
            WHERE user_id = #{userId} AND status = 'ONLINE'
            """)
    int disconnectClient(@Param("userId") long userId, @Param("now") OffsetDateTime now);
}
