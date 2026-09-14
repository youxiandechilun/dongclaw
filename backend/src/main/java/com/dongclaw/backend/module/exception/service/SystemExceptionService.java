package com.dongclaw.backend.module.exception.service;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.service.AdminOperationLogService;
import com.dongclaw.backend.module.exception.mapper.SystemExceptionMapper;
import com.dongclaw.backend.module.exception.model.ExceptionModels;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;

@Service
public class SystemExceptionService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final SystemExceptionMapper exceptionMapper;
    private final AdminOperationLogService operationLogService;
    private final PublicIdGenerator publicIdGenerator;

    public SystemExceptionService(
            SystemExceptionMapper exceptionMapper,
            AdminOperationLogService operationLogService,
            PublicIdGenerator publicIdGenerator) {
        this.exceptionMapper = exceptionMapper;
        this.operationLogService = operationLogService;
        this.publicIdGenerator = publicIdGenerator;
    }

    @Transactional
    public PageResult<ExceptionModels.ListItem> page(PageQuery query) {
        synchronizeDetectedExceptions();
        final long total = exceptionMapper.count();
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        return PageResult.of(
                exceptionMapper.page(query.pageSize(), query.offset()),
                query.pageNo(), query.pageSize(), total);
    }

    @Transactional
    public ExceptionModels.Detail detail(String exceptionId) {
        synchronizeDetectedExceptions();
        return detail(required(exceptionId));
    }

    @Transactional
    public ExceptionModels.Detail resolve(
            String exceptionId, ExceptionModels.ActionRequest request,
            AdminPrincipal principal, String ipAddress) {
        return act(exceptionId, request, principal, ipAddress,
                ExceptionModels.ActionType.RESOLVE, ExceptionModels.Status.RESOLVED,
                AdminOperationEventType.SYSTEM_EXCEPTION_RESOLVED);
    }

    @Transactional
    public ExceptionModels.Detail ignore(
            String exceptionId, ExceptionModels.ActionRequest request,
            AdminPrincipal principal, String ipAddress) {
        return act(exceptionId, request, principal, ipAddress,
                ExceptionModels.ActionType.IGNORE, ExceptionModels.Status.IGNORED,
                AdminOperationEventType.SYSTEM_EXCEPTION_IGNORED);
    }

    @Transactional
    public ExceptionModels.Detail watch(
            String exceptionId, ExceptionModels.ActionRequest request,
            AdminPrincipal principal, String ipAddress) {
        return act(exceptionId, request, principal, ipAddress,
                ExceptionModels.ActionType.WATCH, ExceptionModels.Status.WATCHING,
                AdminOperationEventType.SYSTEM_EXCEPTION_WATCHED);
    }

    private ExceptionModels.Detail act(
            String exceptionId, ExceptionModels.ActionRequest request,
            AdminPrincipal principal, String ipAddress,
            ExceptionModels.ActionType actionType, ExceptionModels.Status resultingStatus,
            AdminOperationEventType operationEvent) {
        final ExceptionModels.Record current = required(exceptionId);
        validateTransition(current.status(), actionType);
        final long version = parseVersion(request.version());
        if (current.version() != version) {
            throw versionConflict();
        }
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        final String reason = request.reason().strip();
        if (exceptionMapper.updateStatus(
                current.id(), version, resultingStatus, principal.administratorId(),
                reason, now) != 1) {
            throw versionConflict();
        }
        if (exceptionMapper.insertAction(
                publicIdGenerator.generate(), current.id(), actionType,
                current.status(), resultingStatus, reason,
                principal.administratorId()) != 1) {
            throw new IllegalStateException("异常处理记录写入异常");
        }
        operationLogService.recordSuccess(
                principal.administratorId(), operationEvent,
                AdminResourceType.SYSTEM_EXCEPTION, exceptionId, ipAddress);
        return detail(required(exceptionId));
    }

    private void synchronizeDetectedExceptions() {
        for (ExceptionModels.Candidate candidate : exceptionMapper.detectedCandidates()) {
            exceptionMapper.insertDetected(publicIdGenerator.generate(), candidate);
        }
    }

    private ExceptionModels.Detail detail(ExceptionModels.Record record) {
        return new ExceptionModels.Detail(
                record.publicId(), record.level(), record.exceptionType(),
                record.relatedObjectType(), record.relatedObjectPublicId(),
                record.impact(), record.suggestedAction(), record.evidenceCode(),
                record.status(), record.occurredAt(), record.handlingReason(),
                record.handledAt(), Long.toString(record.version()),
                exceptionMapper.actions(record.id()));
    }

    private ExceptionModels.Record required(String exceptionId) {
        final ExceptionModels.Record record = exceptionMapper.findForUpdate(exceptionId);
        if (record == null) {
            throw new BusinessException(
                    BusinessCode.SYSTEM_EXCEPTION_NOT_FOUND, "异常记录不存在");
        }
        return record;
    }

    private void validateTransition(
            ExceptionModels.Status current, ExceptionModels.ActionType actionType) {
        if (current == ExceptionModels.Status.RESOLVED
                || current == ExceptionModels.Status.IGNORED
                || (actionType == ExceptionModels.ActionType.WATCH
                && current == ExceptionModels.Status.WATCHING)) {
            throw new BusinessException(
                    BusinessCode.SYSTEM_EXCEPTION_STATUS_CONFLICT,
                    "当前异常状态不能执行该处理动作");
        }
    }

    private long parseVersion(String version) {
        try {
            return Long.parseLong(version);
        } catch (NumberFormatException exception) {
            throw versionConflict();
        }
    }

    private BusinessException versionConflict() {
        return new BusinessException(
                BusinessCode.COMMON_VERSION_CONFLICT,
                "异常记录已经变化，请刷新后重试");
    }
}
