package com.dongclaw.backend.module.security.mapper;

import com.dongclaw.backend.module.security.model.record.event.SecurityLoginEventCreation;
import com.dongclaw.backend.module.security.model.record.event.SecurityRiskEventCreation;
import com.dongclaw.backend.module.security.model.response.SecurityLoginEventResponse;
import com.dongclaw.backend.module.security.model.response.SecurityRiskEventResponse;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface SecurityEventMapper {

    @Insert("""
            INSERT INTO security_login_events (
                public_id, principal_type, principal_public_id, authentication_method,
                outcome, business_code, ip_address_masked, ip_address_hash,
                request_id, occurred_at
            ) VALUES (
                #{publicId}, #{principalType}, #{principalPublicId}, #{authenticationMethod},
                #{outcome}, #{businessCode}, #{ipAddressMasked}, #{ipAddressHash},
                #{requestId}, #{occurredAt}
            )
            """)
    int insertLoginEvent(SecurityLoginEventCreation event);

    @Insert("""
            INSERT INTO security_risk_events (
                public_id, event_type, risk_level, subject_type, subject_reference,
                business_code, source_public_id, status, occurred_at
            ) VALUES (
                #{publicId}, #{eventType}, #{riskLevel}, #{subjectType}, #{subjectReference},
                #{businessCode}, #{sourcePublicId}, #{status}, #{occurredAt}
            )
            """)
    int insertRiskEvent(SecurityRiskEventCreation event);

    @Select("SELECT COUNT(*) FROM security_login_events")
    long countLoginEvents();

    @Select("""
            SELECT public_id AS record_id, principal_type, principal_public_id AS principal_id,
                   authentication_method, outcome, business_code, ip_address_masked,
                   request_id, occurred_at
            FROM security_login_events
            ORDER BY occurred_at DESC, id DESC
            LIMIT #{limit} OFFSET #{offset}
            """)
    List<SecurityLoginEventResponse> loginEvents(
            @Param("limit") int limit,
            @Param("offset") int offset);

    @Select("SELECT COUNT(*) FROM security_risk_events")
    long countRiskEvents();

    @Select("""
            SELECT public_id AS record_id, event_type AS type, risk_level,
                   subject_type, subject_reference AS subject, business_code,
                   source_public_id AS source_id, status, occurred_at,
                   resolved_at, CAST(version AS CHAR) AS version
            FROM security_risk_events
            ORDER BY occurred_at DESC, id DESC
            LIMIT #{limit} OFFSET #{offset}
            """)
    List<SecurityRiskEventResponse> riskEvents(
            @Param("limit") int limit,
            @Param("offset") int offset);
}
