package com.dongclaw.backend.module.supportrequest.service;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.security.DigestService;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.common.web.UserPrincipal;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.service.AdminOperationLogService;
import com.dongclaw.backend.module.supportrequest.mapper.UserServiceRequestMapper;
import com.dongclaw.backend.module.supportrequest.model.ServiceRequestCommands;
import com.dongclaw.backend.module.supportrequest.model.ServiceRequestEnums;
import com.dongclaw.backend.module.supportrequest.model.ServiceRequestRecords;
import com.dongclaw.backend.module.supportrequest.model.ServiceRequestRequests;
import com.dongclaw.backend.module.supportrequest.model.ServiceRequestResponses;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

@Service
public class UserServiceRequestService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");
    private static final int CANCELLATION_DEADLINE_DAYS = 7;

    private final UserServiceRequestMapper requestMapper;
    private final AdminOperationLogService operationLogService;
    private final PublicIdGenerator publicIdGenerator;
    private final DigestService digestService;

    public UserServiceRequestService(
            UserServiceRequestMapper requestMapper,
            AdminOperationLogService operationLogService,
            PublicIdGenerator publicIdGenerator,
            DigestService digestService) {
        this.requestMapper = requestMapper;
        this.operationLogService = operationLogService;
        this.publicIdGenerator = publicIdGenerator;
        this.digestService = digestService;
    }

    public PageResult<ServiceRequestResponses.Summary> page(PageQuery query) {
        final long total = requestMapper.count();
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        return PageResult.of(requestMapper.page(query.pageSize(), query.offset())
                        .stream().map(this::summary).toList(),
                query.pageNo(), query.pageSize(), total);
    }

    public ServiceRequestResponses.Detail detail(String requestId) {
        return detailResponse(required(requestId));
    }

    public ServiceRequestResponses.CancellationAvailability cancellationAvailability(
            UserPrincipal principal) {
        final ServiceRequestRecords.Request active =
                requestMapper.activeCancellation(principal.userId());
        if (active != null) {
            return new ServiceRequestResponses.CancellationAvailability(
                    false, "已有账号注销申请正在处理", active.publicId());
        }
        final ServiceRequestRecords.CancellationBlockers blockers =
                requestMapper.cancellationBlockers(principal.userId());
        return new ServiceRequestResponses.CancellationAvailability(
                !blockers.blocked(), blockers.blocked() ? blockerMessage(blockers) : null, null);
    }

    @Transactional
    public void requestPersonalDataAccess(UserPrincipal principal, String idempotencyKey) {
        final String keyHash = digestService.sha256(
                principal.userId() + "\nPERSONAL_DATA_ACCESS\n" + idempotencyKey.strip());
        final String fingerprint = digestService.sha256("PERSONAL_DATA_ACCESS");
        final ServiceRequestRecords.Request repeated =
                requestMapper.findByIdempotency(principal.userId(), keyHash);
        if (repeated != null) {
            if (repeated.requestType() != ServiceRequestEnums.Type.PERSONAL_DATA_ACCESS
                    || !repeated.requestFingerprint().equals(fingerprint)) {
                throw new BusinessException(
                        BusinessCode.COMMON_IDEMPOTENCY_CONFLICT,
                        "相同幂等键已经用于其他用户请求");
            }
            return;
        }
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        if (requestMapper.insert(new ServiceRequestCommands.Create(
                publicIdGenerator.generate(), principal.userId(),
                ServiceRequestEnums.Type.PERSONAL_DATA_ACCESS,
                ServiceRequestEnums.Source.CLIENT, ServiceRequestEnums.Priority.NORMAL,
                "个人数据导出申请", "用户通过客户端申请导出云端个人数据",
                null, null, now.plusDays(30), now, keyHash, fingerprint)) != 1) {
            throw new IllegalStateException("个人数据导出申请写入异常");
        }
    }

    @Transactional
    public ServiceRequestResponses.CancellationResult requestCancellation(
            UserPrincipal principal, ServiceRequestRequests.Cancellation request,
            String idempotencyKey) {
        final String keyHash = digestService.sha256(
                principal.userId() + "\n" + idempotencyKey.strip());
        final String fingerprint = digestService.sha256(request.reason().strip());
        final ServiceRequestRecords.Request repeated =
                requestMapper.findByIdempotency(principal.userId(), keyHash);
        if (repeated != null) {
            if (!repeated.requestFingerprint().equals(fingerprint)) {
                throw new BusinessException(
                        BusinessCode.COMMON_IDEMPOTENCY_CONFLICT,
                        "相同幂等键已经用于不同的注销申请");
            }
            return cancellationResult(repeated);
        }
        final ServiceRequestRecords.Request active =
                requestMapper.activeCancellation(principal.userId());
        if (active != null) {
            return cancellationResult(active);
        }
        ensureCancellationAllowed(principal.userId());

        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        final String publicId = publicIdGenerator.generate();
        try {
            if (requestMapper.insert(new ServiceRequestCommands.Create(
                    publicId, principal.userId(), ServiceRequestEnums.Type.ACCOUNT_CANCELLATION,
                    ServiceRequestEnums.Source.CLIENT, ServiceRequestEnums.Priority.HIGH,
                    "账号注销申请", request.reason().strip(), null, null,
                    now.plusDays(CANCELLATION_DEADLINE_DAYS), now,
                    keyHash, fingerprint)) != 1) {
                throw new IllegalStateException("注销申请写入异常");
            }
        } catch (DuplicateKeyException exception) {
            final ServiceRequestRecords.Request concurrent =
                    requestMapper.activeCancellation(principal.userId());
            if (concurrent != null) {
                return cancellationResult(concurrent);
            }
            throw exception;
        }
        return cancellationResult(required(publicId));
    }

    @Transactional
    public ServiceRequestResponses.Detail accept(
            String requestId, AdminPrincipal principal, String ipAddress) {
        final ServiceRequestRecords.Request current = requiredForUpdate(requestId);
        if (current.status() != ServiceRequestEnums.Status.SUBMITTED) {
            throw statusConflict("只有待受理请求可以受理");
        }
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        if (requestMapper.accept(
                current.id(), current.version(), principal.administratorId(), now) != 1) {
            throw versionConflict();
        }
        insertRecord(current.id(), principal.administratorId(),
                ServiceRequestEnums.RecordType.ACCEPTED, "管理员已受理请求");
        audit(principal, AdminOperationEventType.USER_SERVICE_REQUEST_ACCEPTED,
                requestId, ipAddress);
        return detail(requestId);
    }

    @Transactional
    public ServiceRequestResponses.Detail addProcessingRecord(
            String requestId, ServiceRequestRequests.ProcessingRecord request,
            AdminPrincipal principal, String ipAddress) {
        final ServiceRequestRecords.Request current = requiredForUpdate(requestId);
        if (current.status() != ServiceRequestEnums.Status.ACCEPTED
                && current.status() != ServiceRequestEnums.Status.PROCESSING) {
            throw statusConflict("只有已受理或处理中的请求可以新增处理记录");
        }
        if (requestMapper.touchProcessing(
                current.id(), parseVersion(request.lockVersion()),
                OffsetDateTime.now(BUSINESS_ZONE)) != 1) {
            throw versionConflict();
        }
        insertRecord(current.id(), principal.administratorId(),
                ServiceRequestEnums.RecordType.PROCESSING_NOTE, request.content().strip());
        audit(principal, AdminOperationEventType.USER_SERVICE_REQUEST_RECORDED,
                requestId, ipAddress);
        return detail(requestId);
    }

    @Transactional
    public ServiceRequestResponses.Detail resolve(
            String requestId, ServiceRequestRequests.Resolve request,
            AdminPrincipal principal, String ipAddress) {
        final ServiceRequestRecords.Request current = requiredForUpdate(requestId);
        if (current.status() != ServiceRequestEnums.Status.ACCEPTED
                && current.status() != ServiceRequestEnums.Status.PROCESSING) {
            throw statusConflict("只有已受理或处理中的请求可以完结");
        }
        if (current.requestType() == ServiceRequestEnums.Type.ACCOUNT_CANCELLATION
                && request.resolution() == ServiceRequestEnums.Resolution.RESOLVED) {
            ensureCancellationAllowed(current.userId());
        }
        final ServiceRequestEnums.Status target =
                request.resolution() == ServiceRequestEnums.Resolution.RESOLVED
                        ? ServiceRequestEnums.Status.RESOLVED
                        : ServiceRequestEnums.Status.REJECTED;
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        if (requestMapper.resolve(
                current.id(), parseVersion(request.lockVersion()), target,
                principal.administratorId(), request.summary().strip(), now) != 1) {
            throw versionConflict();
        }
        if (current.requestType() == ServiceRequestEnums.Type.ACCOUNT_CANCELLATION
                && target == ServiceRequestEnums.Status.RESOLVED) {
            closeAccount(current.userId(), principal.administratorId(), now);
        }
        insertRecord(current.id(), principal.administratorId(),
                target == ServiceRequestEnums.Status.RESOLVED
                        ? ServiceRequestEnums.RecordType.RESOLVED
                        : ServiceRequestEnums.RecordType.REJECTED,
                request.summary().strip());
        audit(principal, AdminOperationEventType.USER_SERVICE_REQUEST_RESOLVED,
                requestId, ipAddress);
        return detail(requestId);
    }

    private void ensureCancellationAllowed(long userId) {
        final ServiceRequestRecords.CancellationBlockers blockers =
                requestMapper.cancellationBlockers(userId);
        if (blockers.blocked()) {
            throw new BusinessException(
                    BusinessCode.USER_CANCELLATION_BLOCKED,
                    blockerMessage(blockers));
        }
    }

    private String blockerMessage(ServiceRequestRecords.CancellationBlockers blockers) {
        return "存在未完成业务：支付订单 " + blockers.unfinishedOrders()
                + "、退款 " + blockers.unfinishedRefunds()
                + "、任务 " + blockers.unfinishedTasks()
                + "、发票 " + blockers.unfinishedInvoices();
    }

    private void closeAccount(long userId, long administratorId, OffsetDateTime now) {
        if (requestMapper.closeUser(userId, administratorId, now) != 1) {
            throw statusConflict("用户账号已经关闭或状态发生变化");
        }
        requestMapper.revokeSessions(userId, now);
        requestMapper.unbindDevices(userId, now);
        requestMapper.revokeChatBindings(userId, now);
        requestMapper.disconnectClient(userId, now);
    }

    private void insertRecord(
            long requestId, long administratorId,
            ServiceRequestEnums.RecordType type, String content) {
        if (requestMapper.insertRecord(
                publicIdGenerator.generate(), requestId, administratorId, type, content) != 1) {
            throw new IllegalStateException("用户请求处理记录写入异常");
        }
    }

    private ServiceRequestRecords.Request required(String requestId) {
        final ServiceRequestRecords.Request request = requestMapper.find(requestId);
        if (request == null) {
            throw notFound();
        }
        return request;
    }

    private ServiceRequestRecords.Request requiredForUpdate(String requestId) {
        final ServiceRequestRecords.Request request = requestMapper.findForUpdate(requestId);
        if (request == null) {
            throw notFound();
        }
        return request;
    }

    private ServiceRequestResponses.Summary summary(ServiceRequestRecords.Request request) {
        return new ServiceRequestResponses.Summary(
                request.publicId(), request.userPublicId(), request.requestType(),
                request.source(), request.priority(), request.status(), request.submittedAt(),
                request.lastProcessedAt(), request.deadlineAt(),
                request.relatedObjectPublicId(), Long.toString(request.version()));
    }

    private ServiceRequestResponses.Detail detailResponse(ServiceRequestRecords.Request request) {
        final List<ServiceRequestResponses.ProcessingRecord> records =
                requestMapper.records(request.id()).stream()
                        .map(item -> new ServiceRequestResponses.ProcessingRecord(
                                item.publicId(), item.recordType(), item.content(),
                                item.administratorPublicId(), item.administratorName(),
                                item.createdAt()))
                        .toList();
        return new ServiceRequestResponses.Detail(
                request.publicId(), request.userPublicId(), request.requestType(),
                request.source(), request.priority(), request.status(), request.subject(),
                request.description(), request.relatedObjectType(),
                request.relatedObjectPublicId(), request.submittedAt(), request.acceptedAt(),
                request.lastProcessedAt(), request.deadlineAt(), request.resolvedAt(),
                request.resolutionSummary(), Long.toString(request.version()), records);
    }

    private ServiceRequestResponses.CancellationResult cancellationResult(
            ServiceRequestRecords.Request request) {
        return new ServiceRequestResponses.CancellationResult(
                request.publicId(), request.status(),
                request.submittedAt(), request.deadlineAt());
    }

    private long parseVersion(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException exception) {
            throw new BusinessException(BusinessCode.COMMON_VALIDATION_FAILED, "乐观锁版本无效");
        }
    }

    private void audit(
            AdminPrincipal principal, AdminOperationEventType event,
            String requestId, String ipAddress) {
        operationLogService.recordSuccess(
                principal.administratorId(), event,
                AdminResourceType.USER_SERVICE_REQUEST, requestId, ipAddress);
    }

    private BusinessException notFound() {
        return new BusinessException(
                BusinessCode.USER_SERVICE_REQUEST_NOT_FOUND, "用户服务请求不存在");
    }

    private BusinessException statusConflict(String message) {
        return new BusinessException(BusinessCode.USER_SERVICE_REQUEST_STATUS_CONFLICT, message);
    }

    private BusinessException versionConflict() {
        return new BusinessException(
                BusinessCode.COMMON_VERSION_CONFLICT, "用户请求已经发生变化，请刷新后重试");
    }
}
