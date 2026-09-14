package com.dongclaw.backend.module.auth.service;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.auth.mapper.AdminAccountMapper;
import com.dongclaw.backend.module.auth.mapper.AdminOperationLogMapper;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.model.record.AdminAccountRecord;
import com.dongclaw.backend.module.auth.model.record.AdminOperationLogCreation;
import com.dongclaw.backend.module.auth.support.AdminAuthPolicy;
import com.dongclaw.backend.module.security.service.SecurityEventService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;

@Service
public class AdminLoginFailureService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final AdminAccountMapper adminAccountMapper;
    private final AdminOperationLogMapper adminOperationLogMapper;
    private final PublicIdGenerator publicIdGenerator;
    private final SecurityEventService securityEventService;

    public AdminLoginFailureService(
            AdminAccountMapper adminAccountMapper,
            AdminOperationLogMapper adminOperationLogMapper,
            PublicIdGenerator publicIdGenerator,
            SecurityEventService securityEventService) {
        this.adminAccountMapper = adminAccountMapper;
        this.adminOperationLogMapper = adminOperationLogMapper;
        this.publicIdGenerator = publicIdGenerator;
        this.securityEventService = securityEventService;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordKnownAccountFailure(AdminAccountRecord account, String ipAddress) {
        final int affected = adminAccountMapper.incrementFailedLoginCount(account.id());
        if (affected != 1) {
            throw new IllegalStateException("管理员登录失败次数更新异常");
        }
        if (account.failedLoginCount() + 1 >= AdminAuthPolicy.MAX_ACCOUNT_FAILURES) {
            final OffsetDateTime lockedUntil = OffsetDateTime.now(BUSINESS_ZONE)
                    .plus(AdminAuthPolicy.ACCOUNT_LOCK_DURATION);
            if (adminAccountMapper.updateLockedUntil(account.id(), lockedUntil) != 1) {
                throw new IllegalStateException("管理员账号锁定更新异常");
            }
        }
        insertFailureLog(account.id(), account.publicId(), ipAddress, BusinessCode.AUTH_INVALID_CREDENTIALS);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordUnknownAccountFailure(String ipAddress) {
        insertFailureLog(null, null, ipAddress, BusinessCode.AUTH_INVALID_CREDENTIALS);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordLockedAccountFailure(AdminAccountRecord account, String ipAddress) {
        insertFailureLog(account.id(), account.publicId(), ipAddress, BusinessCode.AUTH_INVALID_CREDENTIALS);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordForbiddenAccount(AdminAccountRecord account, String ipAddress) {
        insertFailureLog(account.id(), account.publicId(), ipAddress, BusinessCode.AUTH_FORBIDDEN);
    }

    private void insertFailureLog(
            Long administratorId,
            String administratorPublicId,
            String ipAddress,
            String businessCode) {
        final AdminOperationLogCreation log = new AdminOperationLogCreation(
                publicIdGenerator.generate(),
                administratorId,
                AdminOperationEventType.LOGIN_FAILURE,
                AdminResourceType.ADMINISTRATOR,
                administratorPublicId,
                businessCode,
                RequestContext.requestId(),
                ipAddress);
        if (adminOperationLogMapper.insert(log) != 1) {
            throw new IllegalStateException("管理员登录失败日志写入异常");
        }
        securityEventService.recordFailedAdministratorLogin(
                administratorPublicId, businessCode, ipAddress);
    }
}
