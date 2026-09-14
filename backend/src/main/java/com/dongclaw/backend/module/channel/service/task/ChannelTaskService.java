package com.dongclaw.backend.module.channel.service.task;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.UserPrincipal;
import com.dongclaw.backend.module.channel.mapper.ChannelCallbackMapper;
import com.dongclaw.backend.module.channel.mapper.ChannelTaskMapper;
import com.dongclaw.backend.module.channel.model.ChannelEnums;
import com.dongclaw.backend.module.channel.model.command.ChannelCommands;
import com.dongclaw.backend.module.channel.model.record.ChannelRecords;
import com.dongclaw.backend.module.channel.model.request.ClientChannelRequests;
import com.dongclaw.backend.module.channel.model.response.ChannelResponses;
import com.dongclaw.backend.module.channel.support.ChannelGatewaySecurityService;
import com.dongclaw.backend.module.channel.support.ChannelTokenService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

@Service
public class ChannelTaskService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final ChannelCallbackMapper callbackMapper;
    private final ChannelTaskMapper taskMapper;
    private final ChannelGatewaySecurityService gatewaySecurityService;
    private final ChannelTokenService tokenService;
    private final PublicIdGenerator publicIdGenerator;

    public ChannelTaskService(
            ChannelCallbackMapper callbackMapper,
            ChannelTaskMapper taskMapper,
            ChannelGatewaySecurityService gatewaySecurityService,
            ChannelTokenService tokenService,
            PublicIdGenerator publicIdGenerator) {
        this.callbackMapper = callbackMapper;
        this.taskMapper = taskMapper;
        this.gatewaySecurityService = gatewaySecurityService;
        this.tokenService = tokenService;
        this.publicIdGenerator = publicIdGenerator;
    }

    @Transactional
    public ChannelResponses.TaskDispatch preflight(
            ClientChannelRequests.TaskPreflight request,
            String timestamp, String signature) {
        final ChannelRecords.Configuration channel = callbackMapper.findActiveChannel(request.channelId());
        if (channel == null) {
            throw new BusinessException(BusinessCode.CHAT_CHANNEL_NOT_FOUND, "手机任务对应的生效渠道不存在");
        }
        gatewaySecurityService.verify(channel, timestamp, signature, canonical(request));
        final String identityHash = gatewaySecurityService.identityHash(
                channel, request.platformUserId());
        final ChannelRecords.DispatchBinding binding = taskMapper.findBinding(
                channel.channelId(), identityHash);
        if (binding == null) {
            throw new BusinessException(BusinessCode.CHAT_BINDING_NOT_FOUND, "手机平台身份尚未绑定");
        }
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        final ChannelRecords.DispatchPresence presence = taskMapper.findOnlinePresence(
                binding.userId(), now);
        if (presence == null) {
            throw new BusinessException(
                    BusinessCode.CHAT_CLIENT_OFFLINE,
                    "请连接 dongclaw U 盘并启动通过完整性自检的客户端");
        }
        final String eventHash = tokenService.sha256(
                channel.channelId() + "\n" + request.platformEventId());
        final ChannelRecords.Task existing = taskMapper.findByEvent(channel.channelId(), eventHash);
        if (existing != null) {
            return dispatch(existing, true);
        }
        final ChannelCommands.CreateTask creation = new ChannelCommands.CreateTask(
                publicIdGenerator.generate(), channel.channelId(), binding.id(), binding.userId(),
                presence.id(), eventHash, request.sourceType(), request.contentSha256(),
                request.assistantId());
        if (taskMapper.insert(creation) != 1) {
            final ChannelRecords.Task concurrent = taskMapper.findByEvent(
                    channel.channelId(), eventHash);
            if (concurrent == null) {
                throw new IllegalStateException("手机任务幂等记录无法读取");
            }
            return dispatch(concurrent, true);
        }
        return dispatch(taskMapper.findByEvent(channel.channelId(), eventHash), false);
    }

    public PageResult<ChannelResponses.TaskMetadata> page(PageQuery query) {
        final long total = taskMapper.count();
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        final List<ChannelResponses.TaskMetadata> items = taskMapper.page(
                        query.pageSize(), query.offset()).stream()
                .map(this::response)
                .toList();
        return PageResult.of(items, query.pageNo(), query.pageSize(), total);
    }

    public ChannelResponses.TaskMetadata detail(String taskId) {
        return response(required(taskId));
    }

    @Transactional
    public ChannelResponses.TaskMetadata update(
            UserPrincipal principal, String taskId, ClientChannelRequests.TaskUpdate request) {
        final ChannelRecords.Task current = taskMapper.findOwnedForUpdate(
                principal.userId(), taskId);
        if (current == null) {
            throw new BusinessException(BusinessCode.COMMON_RESOURCE_NOT_FOUND, "手机任务不存在");
        }
        requireTransition(current.status(), request.status());
        final Long aiTaskId = resolveAiTaskId(principal.userId(), request.aiTaskId());
        if (taskMapper.transition(
                current.id(), current.version(), current.status(), request.status(), aiTaskId,
                request.estimatedPoints(), request.settledPoints(), request.durationMs(),
                normalized(request.errorCode()), OffsetDateTime.now(BUSINESS_ZONE)) != 1) {
            throw new BusinessException(
                    BusinessCode.COMMON_VERSION_CONFLICT, "手机任务状态已发生变化，请刷新后重试");
        }
        return detail(taskId);
    }

    private void requireTransition(
            ChannelEnums.TaskStatus current, ChannelEnums.TaskStatus target) {
        final boolean allowed = switch (current) {
            case WAITING_CLIENT_CONFIRMATION -> target == ChannelEnums.TaskStatus.ACCEPTED
                    || target == ChannelEnums.TaskStatus.CANCELLED;
            case ACCEPTED -> target == ChannelEnums.TaskStatus.RUNNING
                    || target == ChannelEnums.TaskStatus.CANCELLED;
            case RUNNING -> target == ChannelEnums.TaskStatus.SUCCEEDED
                    || target == ChannelEnums.TaskStatus.FAILED
                    || target == ChannelEnums.TaskStatus.CANCELLED;
            case SUCCEEDED, FAILED, CANCELLED -> false;
        };
        if (!allowed) {
            throw new BusinessException(
                    BusinessCode.AI_TASK_STATUS_CONFLICT, "手机任务状态流转无效");
        }
    }

    private Long resolveAiTaskId(long userId, String publicId) {
        if (publicId == null) {
            return null;
        }
        final Long id = taskMapper.findOwnedAiTaskId(userId, publicId);
        if (id == null) {
            throw new BusinessException(BusinessCode.AI_TASK_NOT_FOUND, "关联 AI 任务不存在");
        }
        return id;
    }

    private ChannelRecords.Task required(String taskId) {
        final ChannelRecords.Task task = taskMapper.find(taskId);
        if (task == null) {
            throw new BusinessException(BusinessCode.COMMON_RESOURCE_NOT_FOUND, "手机任务不存在");
        }
        return task;
    }

    private ChannelResponses.TaskDispatch dispatch(ChannelRecords.Task task, boolean duplicate) {
        return new ChannelResponses.TaskDispatch(
                task.publicId(), task.presencePublicId(), task.status(), duplicate);
    }

    private ChannelResponses.TaskMetadata response(ChannelRecords.Task task) {
        return new ChannelResponses.TaskMetadata(
                task.publicId(), task.channelPublicId(), task.platformKey(), task.channelName(),
                task.bindingPublicId(), task.userPublicId(), task.presencePublicId(),
                task.sourceType(), task.contentSha256(), task.assistantPublicId(),
                task.aiTaskPublicId(), task.status(), string(task.estimatedPoints()),
                string(task.settledPoints()), string(task.durationMs()), task.errorCode(),
                task.clientConfirmedAt(), task.startedAt(), task.completedAt(),
                task.createdAt(), task.updatedAt(), Long.toString(task.version()));
    }

    private String canonical(ClientChannelRequests.TaskPreflight request) {
        return String.join("\n",
                request.channelId(), request.platformEventId(), request.platformUserId(),
                request.sourceType().name(), request.contentSha256(),
                request.assistantId() == null ? "" : request.assistantId(),
                request.occurredAt().toString());
    }

    private String string(Long value) {
        return value == null ? null : Long.toString(value);
    }

    private String normalized(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
