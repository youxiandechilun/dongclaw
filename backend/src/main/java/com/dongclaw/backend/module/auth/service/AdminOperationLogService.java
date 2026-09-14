package com.dongclaw.backend.module.auth.service;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.auth.mapper.AdminOperationLogMapper;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.model.record.AdminOperationLogCreation;
import com.dongclaw.backend.module.auth.model.response.AdminOperationLogResponse;
import org.springframework.stereotype.Service;

@Service
public class AdminOperationLogService {

    private final AdminOperationLogMapper adminOperationLogMapper;
    private final PublicIdGenerator publicIdGenerator;

    public AdminOperationLogService(
            AdminOperationLogMapper adminOperationLogMapper,
            PublicIdGenerator publicIdGenerator) {
        this.adminOperationLogMapper = adminOperationLogMapper;
        this.publicIdGenerator = publicIdGenerator;
    }

    public void recordSuccess(
            long administratorId,
            AdminOperationEventType eventType,
            AdminResourceType resourceType,
            String resourcePublicId,
            String ipAddress) {
        final AdminOperationLogCreation log = new AdminOperationLogCreation(
                publicIdGenerator.generate(),
                administratorId,
                eventType,
                resourceType,
                resourcePublicId,
                BusinessCode.COMMON_SUCCESS,
                RequestContext.requestId(),
                ipAddress);
        if (adminOperationLogMapper.insert(log) != 1) {
            throw new IllegalStateException("管理员操作日志写入异常");
        }
    }

    public PageResult<AdminOperationLogResponse> page(PageQuery query) {
        final long total = adminOperationLogMapper.count();
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        return PageResult.of(
                adminOperationLogMapper.page(query.pageSize(), query.offset()).stream()
                        .map(log -> new AdminOperationLogResponse(
                                log.createdAt(),
                                log.resourcePublicId() == null
                                        ? log.resourceType().name()
                                        : log.resourceType() + ":" + log.resourcePublicId(),
                                null, null, log.eventType().name(), log.ipAddress(),
                                log.businessCode(), log.requestId(), null))
                        .toList(),
                query.pageNo(), query.pageSize(), total);
    }
}
