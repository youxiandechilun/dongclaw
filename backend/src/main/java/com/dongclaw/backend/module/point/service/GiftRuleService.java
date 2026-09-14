package com.dongclaw.backend.module.point.service;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.service.AdminOperationLogService;
import com.dongclaw.backend.module.point.mapper.GiftRuleMapper;
import com.dongclaw.backend.module.point.model.GiftRuleModels;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;

@Service
public class GiftRuleService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final GiftRuleMapper mapper;
    private final AdminOperationLogService logService;
    private final PublicIdGenerator idGenerator;

    public GiftRuleService(
            GiftRuleMapper mapper,
            AdminOperationLogService logService,
            PublicIdGenerator idGenerator) {
        this.mapper = mapper;
        this.logService = logService;
        this.idGenerator = idGenerator;
    }

    public PageResult<GiftRuleModels.Response> page(PageQuery query) {
        final long total = mapper.count();
        return total == 0 ? PageResult.empty(query.pageNo(), query.pageSize())
                : PageResult.of(mapper.page(query.pageSize(), query.offset()).stream()
                        .map(this::response).toList(), query.pageNo(), query.pageSize(), total);
    }

    @Transactional
    public GiftRuleModels.Response create(GiftRuleModels.Create request,
            AdminPrincipal principal, String ipAddress) {
        if (request.endsAt() != null && request.startsAt() != null
                && !request.endsAt().isAfter(request.startsAt())) {
            throw new BusinessException(
                    BusinessCode.COMMON_VALIDATION_FAILED,
                    "赠送规则结束时间必须晚于开始时间");
        }
        final String id = idGenerator.generate();
        if (mapper.insert(id, mapper.maxVersion(request.ruleKey()) + 1, request,
                principal.administratorId()) != 1) {
            throw new IllegalStateException("赠送规则写入异常");
        }
        record(principal, AdminOperationEventType.GIFT_RULE_CREATED, id, ipAddress);
        return response(required(id));
    }

    @Transactional
    public GiftRuleModels.Response publish(
            String id,
            AdminPrincipal principal,
            String ipAddress) {
        final GiftRuleModels.Record current = required(id);
        if (current.status() != GiftRuleModels.Status.DRAFT) {
            throw new BusinessException(
                    BusinessCode.GIFT_RULE_STATUS_CONFLICT,
                    "只有草稿赠送规则可以发布");
        }
        mapper.supersede(current.ruleKey(), current.ruleType());
        if (mapper.publish(current.id(), current.version(), OffsetDateTime.now(BUSINESS_ZONE)) != 1) {
            throw new BusinessException(
                    BusinessCode.COMMON_VERSION_CONFLICT,
                    "赠送规则已经变化，请刷新后重试");
        }
        record(principal, AdminOperationEventType.GIFT_RULE_PUBLISHED, id, ipAddress);
        return response(required(id));
    }

    private GiftRuleModels.Record required(String id) {
        final GiftRuleModels.Record value = mapper.findForUpdate(id);
        if (value == null) {
            throw new BusinessException(
                    BusinessCode.GIFT_RULE_NOT_FOUND, "赠送规则不存在");
        }
        return value;
    }

    private GiftRuleModels.Response response(GiftRuleModels.Record value) {
        return new GiftRuleModels.Response(value.publicId(), value.ruleKey(),
                Long.toString(value.ruleVersion()), value.ruleType(), value.name(),
                Long.toString(value.giftPoints()), value.startsAt(), value.endsAt(),
                value.perUserLimit(), value.status(), value.publishedAt(),
                Long.toString(value.version()), value.createdAt(), value.updatedAt());
    }

    private void record(
            AdminPrincipal principal,
            AdminOperationEventType event,
            String id,
            String ipAddress) {
        logService.recordSuccess(
                principal.administratorId(), event,
                AdminResourceType.GIFT_RULE, id, ipAddress);
    }
}
