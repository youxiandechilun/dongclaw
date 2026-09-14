package com.dongclaw.backend.module.security.service;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.security.IdentityProtection;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.security.mapper.SecurityEventMapper;
import com.dongclaw.backend.module.security.model.enums.SecurityEventEnums.AuthenticationMethod;
import com.dongclaw.backend.module.security.model.enums.SecurityEventEnums.LoginOutcome;
import com.dongclaw.backend.module.security.model.enums.SecurityEventEnums.PrincipalType;
import com.dongclaw.backend.module.security.model.enums.SecurityEventEnums.RiskEventStatus;
import com.dongclaw.backend.module.security.model.enums.SecurityEventEnums.RiskEventType;
import com.dongclaw.backend.module.security.model.enums.SecurityRiskLevel;
import com.dongclaw.backend.module.security.model.record.event.SecurityLoginEventCreation;
import com.dongclaw.backend.module.security.model.record.event.SecurityRiskEventCreation;
import com.dongclaw.backend.module.security.model.response.SecurityLoginEventResponse;
import com.dongclaw.backend.module.security.model.response.SecurityRiskEventResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;

@Service
public class SecurityEventService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final SecurityEventMapper eventMapper;
    private final PublicIdGenerator publicIdGenerator;

    public SecurityEventService(
            SecurityEventMapper eventMapper,
            PublicIdGenerator publicIdGenerator) {
        this.eventMapper = eventMapper;
        this.publicIdGenerator = publicIdGenerator;
    }

    @Transactional
    public void recordLogin(
            PrincipalType principalType,
            String principalPublicId,
            AuthenticationMethod method,
            LoginOutcome outcome,
            String businessCode,
            String ipAddress) {
        insertLoginEvent(principalType, principalPublicId, method, outcome, businessCode, ipAddress);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordLoginIndependent(
            PrincipalType principalType,
            String principalPublicId,
            AuthenticationMethod method,
            LoginOutcome outcome,
            String businessCode,
            String ipAddress) {
        insertLoginEvent(principalType, principalPublicId, method, outcome, businessCode, ipAddress);
    }

    private void insertLoginEvent(
            PrincipalType principalType,
            String principalPublicId,
            AuthenticationMethod method,
            LoginOutcome outcome,
            String businessCode,
            String ipAddress) {
        final SecurityLoginEventCreation event = new SecurityLoginEventCreation(
                publicIdGenerator.generate(), principalType, principalPublicId,
                method, outcome, businessCode, IdentityProtection.maskIp(ipAddress),
                IdentityProtection.ipHash(ipAddress), RequestContext.requestId(),
                OffsetDateTime.now(BUSINESS_ZONE));
        if (eventMapper.insertLoginEvent(event) != 1) {
            throw new IllegalStateException("登录安全事件写入异常");
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordRisk(
            RiskEventType type,
            SecurityRiskLevel level,
            String subjectType,
            String subjectReference,
            String businessCode,
            String sourcePublicId) {
        final SecurityRiskEventCreation event = new SecurityRiskEventCreation(
                publicIdGenerator.generate(), type, level, subjectType,
                subjectReference, businessCode, sourcePublicId,
                RiskEventStatus.OPEN, OffsetDateTime.now(BUSINESS_ZONE));
        if (eventMapper.insertRiskEvent(event) != 1) {
            throw new IllegalStateException("安全风险事件写入异常");
        }
    }

    public PageResult<SecurityLoginEventResponse> loginEvents(PageQuery query) {
        final long total = eventMapper.countLoginEvents();
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        return PageResult.of(
                eventMapper.loginEvents(query.pageSize(), query.offset()),
                query.pageNo(), query.pageSize(), total);
    }

    public PageResult<SecurityRiskEventResponse> riskEvents(PageQuery query) {
        final long total = eventMapper.countRiskEvents();
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        return PageResult.of(
                eventMapper.riskEvents(query.pageSize(), query.offset()),
                query.pageNo(), query.pageSize(), total);
    }

    public void recordSuccessfulAdministratorLogin(String administratorId, String ipAddress) {
        recordLogin(PrincipalType.ADMINISTRATOR, administratorId,
                AuthenticationMethod.ADMIN_PASSWORD, LoginOutcome.SUCCESS,
                BusinessCode.COMMON_SUCCESS, ipAddress);
    }

    public void recordFailedAdministratorLogin(
            String administratorId, String businessCode, String ipAddress) {
        recordLogin(PrincipalType.ADMINISTRATOR, administratorId,
                AuthenticationMethod.ADMIN_PASSWORD,
                BusinessCode.AUTH_FORBIDDEN.equals(businessCode)
                        ? LoginOutcome.BLOCKED : LoginOutcome.FAILURE,
                businessCode, ipAddress);
    }
}
