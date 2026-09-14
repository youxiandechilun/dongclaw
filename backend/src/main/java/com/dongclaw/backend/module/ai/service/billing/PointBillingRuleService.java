package com.dongclaw.backend.module.ai.service.billing;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.ai.mapper.PointBillingRuleMapper;
import com.dongclaw.backend.module.ai.model.billing.PointBillingRuleCreation;
import com.dongclaw.backend.module.ai.model.billing.PointBillingRuleRecord;
import com.dongclaw.backend.module.ai.model.billing.PointBillingRuleUpdate;
import com.dongclaw.backend.module.ai.model.connection.AiConfigurationStatus;
import com.dongclaw.backend.module.ai.model.request.billing.PointBillingRuleCreateRequest;
import com.dongclaw.backend.module.ai.model.request.billing.PointBillingRuleUpdateRequest;
import com.dongclaw.backend.module.ai.model.response.billing.PointBillingRuleResponse;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.service.AdminOperationLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;

@Service
public class PointBillingRuleService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final PointBillingRuleMapper ruleMapper;
    private final AdminOperationLogService operationLogService;
    private final PublicIdGenerator publicIdGenerator;

    public PointBillingRuleService(
            PointBillingRuleMapper ruleMapper,
            AdminOperationLogService operationLogService,
            PublicIdGenerator publicIdGenerator) {
        this.ruleMapper = ruleMapper;
        this.operationLogService = operationLogService;
        this.publicIdGenerator = publicIdGenerator;
    }

    public PageResult<PointBillingRuleResponse> page(PageQuery query) {
        final long total = ruleMapper.count();
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        return PageResult.of(ruleMapper.page(query).stream().map(this::response).toList(),
                query.pageNo(), query.pageSize(), total);
    }

    public PointBillingRuleResponse detail(String ruleId) {
        return response(required(ruleId));
    }

    @Transactional
    public PointBillingRuleResponse create(
            PointBillingRuleCreateRequest request,
            AdminPrincipal principal,
            String ipAddress) {
        final RuleValues values = values(
                request.reservedPoints(), request.basePoints(), request.inputUnitsPerPoint(),
                request.outputUnitsPerPoint(), request.imagePoints(),
                request.videoSecondPoints(), request.maximumSettledPoints(),
                request.failureChargePoints());
        validate(values);
        final String publicId = publicIdGenerator.generate();
        final PointBillingRuleCreation creation = new PointBillingRuleCreation(
                publicId, request.ruleKey(), request.displayName().strip(), request.sceneCode(),
                ruleMapper.maxVersionForUpdate(request.ruleKey()) + 1,
                AiConfigurationStatus.DRAFT, values.reservedPoints(), values.basePoints(),
                values.inputUnitsPerPoint(), values.outputUnitsPerPoint(), values.imagePoints(),
                values.videoSecondPoints(), values.maximumSettledPoints(),
                values.failureChargePoints(), principal.administratorId());
        if (ruleMapper.insert(creation) != 1) {
            throw new IllegalStateException("积分规则写入异常");
        }
        record(principal, AdminOperationEventType.POINT_BILLING_RULE_CREATED,
                publicId, ipAddress);
        return detail(publicId);
    }

    @Transactional
    public PointBillingRuleResponse update(
            String ruleId,
            PointBillingRuleUpdateRequest request,
            AdminPrincipal principal,
            String ipAddress) {
        final PointBillingRuleRecord current = required(ruleId);
        if (current.status() != AiConfigurationStatus.DRAFT) {
            throw statusConflict("只有草稿状态的积分规则可以修改");
        }
        final RuleValues values = values(
                request.reservedPoints(), request.basePoints(), request.inputUnitsPerPoint(),
                request.outputUnitsPerPoint(), request.imagePoints(),
                request.videoSecondPoints(), request.maximumSettledPoints(),
                request.failureChargePoints());
        validate(values);
        final PointBillingRuleUpdate update = new PointBillingRuleUpdate(
                current.id(), request.displayName().strip(), request.sceneCode(),
                values.reservedPoints(), values.basePoints(),
                values.inputUnitsPerPoint(), values.outputUnitsPerPoint(), values.imagePoints(),
                values.videoSecondPoints(), values.maximumSettledPoints(),
                values.failureChargePoints(), parse(request.version(), "版本号"));
        if (ruleMapper.updateDraft(update) != 1) {
            throw versionConflict();
        }
        record(principal, AdminOperationEventType.POINT_BILLING_RULE_UPDATED,
                ruleId, ipAddress);
        return detail(ruleId);
    }

    @Transactional
    public PointBillingRuleResponse publish(
            String ruleId,
            AdminPrincipal principal,
            String ipAddress) {
        final PointBillingRuleRecord current = required(ruleId);
        if (current.status() != AiConfigurationStatus.DRAFT) {
            throw statusConflict("只有草稿状态的积分规则可以发布");
        }
        ruleMapper.disableOtherActive(current.ruleKey(), current.id());
        if (ruleMapper.publish(current.id(), current.version(),
                OffsetDateTime.now(BUSINESS_ZONE)) != 1) {
            throw versionConflict();
        }
        record(principal, AdminOperationEventType.POINT_BILLING_RULE_PUBLISHED,
                ruleId, ipAddress);
        return detail(ruleId);
    }

    public PointBillingRuleRecord requiredActiveByRuleKey(String ruleKey) {
        final PointBillingRuleRecord rule = ruleMapper.findActiveByKey(ruleKey);
        if (rule == null) {
            throw new BusinessException(BusinessCode.POINT_BILLING_RULE_NOT_FOUND,
                    "积分规则没有生效版本");
        }
        return rule;
    }

    private RuleValues values(
            String reservedPoints,
            String basePoints,
            String inputUnitsPerPoint,
            String outputUnitsPerPoint,
            String imagePoints,
            String videoSecondPoints,
            String maximumSettledPoints,
            String failureChargePoints) {
        return new RuleValues(
                parse(reservedPoints, "预留积分"),
                parse(basePoints, "基础积分"),
                optional(inputUnitsPerPoint, "输入单位换算"),
                optional(outputUnitsPerPoint, "输出单位换算"),
                optional(imagePoints, "图片积分"),
                optional(videoSecondPoints, "视频秒积分"),
                parse(maximumSettledPoints, "最大结算积分"),
                parse(failureChargePoints, "失败保留积分"));
    }

    private void validate(RuleValues values) {
        if (values.reservedPoints() > values.maximumSettledPoints()) {
            throw invalid("预留积分不能超过最大结算积分");
        }
        if (values.basePoints() > values.maximumSettledPoints()) {
            throw invalid("基础积分不能超过最大结算积分");
        }
        if (values.failureChargePoints() > values.reservedPoints()) {
            throw invalid("失败保留积分不能超过预留积分");
        }
    }

    private PointBillingRuleRecord required(String ruleId) {
        final PointBillingRuleRecord rule = ruleMapper.findByPublicId(ruleId);
        if (rule == null) {
            throw new BusinessException(BusinessCode.POINT_BILLING_RULE_NOT_FOUND,
                    "积分规则不存在");
        }
        return rule;
    }

    private PointBillingRuleResponse response(PointBillingRuleRecord rule) {
        return new PointBillingRuleResponse(
                rule.publicId(), rule.ruleKey(), rule.displayName(), rule.sceneCode(),
                Long.toString(rule.ruleVersion()), rule.status(),
                Long.toString(rule.reservedPoints()), Long.toString(rule.basePoints()),
                string(rule.inputUnitsPerPoint()), string(rule.outputUnitsPerPoint()),
                string(rule.imagePoints()), string(rule.videoSecondPoints()),
                Long.toString(rule.maximumSettledPoints()),
                Long.toString(rule.failureChargePoints()), rule.publishedAt(),
                Long.toString(rule.version()), rule.createdAt(), rule.updatedAt());
    }

    private Long optional(String value, String field) {
        return value == null || value.isBlank() ? null : parse(value, field);
    }

    private long parse(String value, String field) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException exception) {
            throw invalid(field + "超出允许范围");
        }
    }

    private String string(Long value) {
        return value == null ? null : Long.toString(value);
    }

    private void record(
            AdminPrincipal principal,
            AdminOperationEventType event,
            String ruleId,
            String ipAddress) {
        operationLogService.recordSuccess(
                principal.administratorId(), event, AdminResourceType.POINT_BILLING_RULE,
                ruleId, ipAddress);
    }

    private BusinessException invalid(String message) {
        return new BusinessException(BusinessCode.POINT_BILLING_RULE_INVALID, message);
    }

    private BusinessException statusConflict(String message) {
        return new BusinessException(BusinessCode.POINT_BILLING_RULE_STATUS_CONFLICT, message);
    }

    private BusinessException versionConflict() {
        return new BusinessException(BusinessCode.COMMON_VERSION_CONFLICT,
                "积分规则已经变化，请刷新后重试");
    }

    private record RuleValues(
            long reservedPoints,
            long basePoints,
            Long inputUnitsPerPoint,
            Long outputUnitsPerPoint,
            Long imagePoints,
            Long videoSecondPoints,
            long maximumSettledPoints,
            long failureChargePoints) {
    }
}
