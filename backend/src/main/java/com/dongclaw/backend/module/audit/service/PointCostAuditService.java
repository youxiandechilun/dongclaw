package com.dongclaw.backend.module.audit.service;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.audit.mapper.PointCostAuditMapper;
import com.dongclaw.backend.module.audit.model.PointCostAuditItemStatus;
import com.dongclaw.backend.module.audit.model.PointCostAuditModels;
import com.dongclaw.backend.module.audit.model.PointCostAuditStatus;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.service.AdminOperationLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

@Service
public class PointCostAuditService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final PointCostAuditMapper auditMapper;
    private final PointCostAuditWorker worker;
    private final AdminOperationLogService operationLogService;
    private final PublicIdGenerator publicIdGenerator;

    public PointCostAuditService(
            PointCostAuditMapper auditMapper,
            PointCostAuditWorker worker,
            AdminOperationLogService operationLogService,
            PublicIdGenerator publicIdGenerator) {
        this.auditMapper = auditMapper;
        this.worker = worker;
        this.operationLogService = operationLogService;
        this.publicIdGenerator = publicIdGenerator;
    }

    public PageResult<PointCostAuditModels.AuditResponse> page(PageQuery query) {
        final long total = auditMapper.count();
        if (total == 0) return PageResult.empty(query.pageNo(), query.pageSize());
        final List<PointCostAuditModels.AuditResponse> items = auditMapper.page(query)
                .stream().map(this::response).toList();
        return PageResult.of(items, query.pageNo(), query.pageSize(), total);
    }

    public PointCostAuditModels.DetailResponse detail(String auditId) {
        final PointCostAuditModels.AuditRecord audit = requiredAudit(auditId);
        return new PointCostAuditModels.DetailResponse(
                response(audit), auditMapper.summaries(audit.id()));
    }

    public PointCostAuditModels.AuditResponse create(
            PointCostAuditModels.CreateRequest request,
            AdminPrincipal principal,
            String ipAddress) {
        final String publicId = publicIdGenerator.generate();
        final PointCostAuditModels.AuditCreation creation = new PointCostAuditModels.AuditCreation(
                publicId, request.date(), PointCostAuditStatus.RUNNING,
                principal.administratorId(), OffsetDateTime.now(BUSINESS_ZONE));
        if (auditMapper.insertAudit(creation) != 1) {
            throw new BusinessException(BusinessCode.RECONCILIATION_ALREADY_RUNNING,
                    "该日期已有正在执行的积分成本核对任务");
        }
        operationLogService.recordSuccess(
                principal.administratorId(), AdminOperationEventType.POINT_COST_AUDIT_CREATED,
                AdminResourceType.POINT_COST_AUDIT, publicId, ipAddress);
        worker.process(publicId);
        return response(requiredAudit(publicId));
    }

    public PageResult<PointCostAuditModels.ItemResponse> items(
            String auditId,
            PointCostAuditModels.ItemQuery query) {
        final PointCostAuditModels.AuditRecord audit = requiredAudit(auditId);
        final long total = auditMapper.countItems(audit.id(), query);
        if (total == 0) return PageResult.empty(query.pageNo(), query.pageSize());
        final List<PointCostAuditModels.ItemResponse> items = auditMapper.pageItems(
                        audit.id(), query, query.pageSize(), query.offset())
                .stream().map(this::itemResponse).toList();
        return PageResult.of(items, query.pageNo(), query.pageSize(), total);
    }

    @Transactional
    public PointCostAuditModels.ItemResponse resolve(
            String auditId,
            String itemId,
            PointCostAuditModels.ResolutionRequest request,
            AdminPrincipal principal,
            String ipAddress) {
        if (request.status() != PointCostAuditItemStatus.RESOLVED
                && request.status() != PointCostAuditItemStatus.IGNORED) {
            throw validation("处理状态只能是 RESOLVED 或 IGNORED");
        }
        final PointCostAuditModels.AuditRecord audit = requiredAudit(auditId);
        final PointCostAuditModels.ItemRecord item = requiredItem(audit.id(), itemId);
        if (item.status() != PointCostAuditItemStatus.OPEN) {
            throw new BusinessException(BusinessCode.COMMON_VERSION_CONFLICT,
                    "该差异已经处理，请刷新后查看");
        }
        if (auditMapper.resolveItem(
                audit.id(), item.id(), request.status(), request.reason(),
                principal.administratorId(), OffsetDateTime.now(BUSINESS_ZONE),
                parseVersion(request.version())) != 1) {
            throw new BusinessException(BusinessCode.COMMON_VERSION_CONFLICT,
                    "差异明细已经变化，请刷新后重试");
        }
        operationLogService.recordSuccess(
                principal.administratorId(), AdminOperationEventType.POINT_COST_AUDIT_ITEM_RESOLVED,
                AdminResourceType.POINT_COST_AUDIT_ITEM, itemId, ipAddress);
        return itemResponse(requiredItem(audit.id(), itemId));
    }

    private PointCostAuditModels.AuditRecord requiredAudit(String publicId) {
        final PointCostAuditModels.AuditRecord record = auditMapper.findAudit(publicId);
        if (record == null) {
            throw new BusinessException(BusinessCode.POINT_COST_AUDIT_NOT_FOUND,
                    "积分成本核对批次不存在");
        }
        return record;
    }

    private PointCostAuditModels.ItemRecord requiredItem(long auditId, String itemId) {
        final PointCostAuditModels.ItemRecord item = auditMapper.findItem(auditId, itemId);
        if (item == null) {
            throw new BusinessException(BusinessCode.POINT_COST_AUDIT_ITEM_NOT_FOUND,
                    "积分成本核对差异不存在");
        }
        return item;
    }

    private PointCostAuditModels.AuditResponse response(PointCostAuditModels.AuditRecord record) {
        return new PointCostAuditModels.AuditResponse(
                record.publicId(), record.auditDate(), record.status(),
                value(record.pointTransactionCount()), value(record.taskCount()),
                value(record.usageRecordCount()), value(record.mismatchCount()),
                value(record.mismatchPoints()), value(record.mismatchCostMinor()),
                record.requestedByPublicId(), record.startedAt(), record.completedAt(),
                record.failureMessage(), Long.toString(record.version()), record.createdAt());
    }

    private PointCostAuditModels.ItemResponse itemResponse(PointCostAuditModels.ItemRecord item) {
        return new PointCostAuditModels.ItemResponse(
                item.publicId(), item.mismatchType(), item.taskPublicId(),
                item.pointTransactionPublicId(), item.usageRecordPublicId(),
                item.providerChargeId(), value(item.pointAmount()),
                value(item.upstreamCostMinor()), item.currency(), item.status(),
                item.resolutionReason(), item.resolvedByPublicId(), item.resolvedAt(),
                Long.toString(item.version()), item.createdAt(), item.updatedAt());
    }

    private String value(Long value) {
        return value == null ? null : Long.toString(value);
    }

    private long parseVersion(String version) {
        try {
            return Long.parseLong(version);
        } catch (NumberFormatException exception) {
            throw validation("版本号超出允许范围");
        }
    }

    private BusinessException validation(String message) {
        return new BusinessException(BusinessCode.COMMON_VALIDATION_FAILED, message);
    }
}
