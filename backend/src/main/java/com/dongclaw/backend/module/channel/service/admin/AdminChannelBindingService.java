package com.dongclaw.backend.module.channel.service.admin;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.service.AdminOperationLogService;
import com.dongclaw.backend.module.channel.mapper.AdminChannelBindingMapper;
import com.dongclaw.backend.module.channel.model.record.ChannelRecords;
import com.dongclaw.backend.module.channel.model.request.AdminChannelRequests;
import com.dongclaw.backend.module.channel.model.response.ChannelResponses;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

@Service
public class AdminChannelBindingService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final AdminChannelBindingMapper bindingMapper;
    private final AdminOperationLogService operationLogService;

    public AdminChannelBindingService(
            AdminChannelBindingMapper bindingMapper,
            AdminOperationLogService operationLogService) {
        this.bindingMapper = bindingMapper;
        this.operationLogService = operationLogService;
    }

    public PageResult<ChannelResponses.AdminBinding> page(PageQuery query) {
        final long total = bindingMapper.count();
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        final List<ChannelResponses.AdminBinding> items = bindingMapper.page(
                        query.pageSize(), query.offset()).stream()
                .map(this::response)
                .toList();
        return PageResult.of(items, query.pageNo(), query.pageSize(), total);
    }

    public ChannelResponses.AdminBinding detail(String bindingId) {
        return response(required(bindingId));
    }

    @Transactional
    public ChannelResponses.AdminBinding revoke(
            String bindingId, AdminChannelRequests.RevokeBinding request,
            AdminPrincipal principal, String ipAddress) {
        final ChannelRecords.Binding binding = required(bindingId);
        if (!"ACTIVE".equals(binding.status())) {
            throw new BusinessException(
                    BusinessCode.CHAT_BINDING_NOT_FOUND, "渠道绑定已经撤销");
        }
        if (bindingMapper.revoke(
                binding.id(), binding.version(), request.reason().strip(),
                OffsetDateTime.now(BUSINESS_ZONE)) != 1) {
            throw new BusinessException(
                    BusinessCode.COMMON_VERSION_CONFLICT, "渠道绑定已发生变化，请刷新后重试");
        }
        operationLogService.recordSuccess(
                principal.administratorId(), AdminOperationEventType.CHAT_BINDING_REVOKED,
                AdminResourceType.CHAT_BINDING, bindingId, ipAddress);
        return detail(bindingId);
    }

    private ChannelRecords.Binding required(String bindingId) {
        final ChannelRecords.Binding binding = bindingMapper.find(bindingId);
        if (binding == null) {
            throw new BusinessException(BusinessCode.CHAT_BINDING_NOT_FOUND, "渠道绑定不存在");
        }
        return binding;
    }

    private ChannelResponses.AdminBinding response(ChannelRecords.Binding binding) {
        return new ChannelResponses.AdminBinding(
                binding.publicId(), binding.userPublicId(), binding.channelPublicId(),
                binding.platformKey(), binding.channelName(), binding.maskedIdentity(),
                binding.status(), binding.riskStatus(), binding.lastUsedAt(),
                binding.createdAt(), binding.updatedAt(), Long.toString(binding.version()));
    }
}
