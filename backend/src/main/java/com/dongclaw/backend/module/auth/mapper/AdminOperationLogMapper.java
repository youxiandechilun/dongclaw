package com.dongclaw.backend.module.auth.mapper;

import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.record.AdminOperationLogCreation;
import com.dongclaw.backend.module.auth.model.record.AdminOperationLogRecord;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface AdminOperationLogMapper {

    @Insert("""
            INSERT INTO admin_operation_logs (
                public_id, administrator_id, event_type, resource_type, resource_public_id,
                business_code, request_id, ip_address
            )
            VALUES (
                #{publicId}, #{administratorId}, #{eventType}, #{resourceType}, #{resourcePublicId},
                #{businessCode}, #{requestId}, #{ipAddress}
            )
            """)
    int insert(AdminOperationLogCreation creation);

    @Select("""
            SELECT COUNT(*)
            FROM admin_operation_logs
            WHERE event_type = #{eventType}
              AND ip_address = #{ipAddress}
              AND created_at >= #{since}
            """)
    long countByEventTypeAndIpSince(
            @Param("eventType") AdminOperationEventType eventType,
            @Param("ipAddress") String ipAddress,
            @Param("since") OffsetDateTime since);

    @Select("SELECT COUNT(*) FROM admin_operation_logs")
    long count();

    @Select("""
            SELECT log.public_id, administrator.public_id AS administrator_public_id,
                   administrator.display_name AS administrator_name,
                   log.event_type, log.resource_type, log.resource_public_id,
                   log.business_code, log.request_id, log.ip_address, log.created_at
            FROM admin_operation_logs log
            INNER JOIN administrators administrator ON administrator.id = log.administrator_id
            ORDER BY log.created_at DESC, log.id DESC
            LIMIT #{limit} OFFSET #{offset}
            """)
    List<AdminOperationLogRecord> page(
            @Param("limit") int limit,
            @Param("offset") int offset);
}
