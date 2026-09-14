package com.dongclaw.backend.module.ai.service.task.client;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.security.TokenGenerator;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.common.web.UserPrincipal;
import com.dongclaw.backend.module.ai.mapper.AiModelMapper;
import com.dongclaw.backend.module.ai.mapper.client.ClientAiTaskMapper;
import com.dongclaw.backend.module.ai.model.billing.PointBillingRuleRecord;
import com.dongclaw.backend.module.ai.model.model.AiModelRecord;
import com.dongclaw.backend.module.ai.model.request.client.CreateClientTaskRequest;
import com.dongclaw.backend.module.ai.model.route.AiSceneCapability;
import com.dongclaw.backend.module.ai.model.route.AiSceneRouteRecord;
import com.dongclaw.backend.module.ai.model.task.client.ClientAiTaskCreation;
import com.dongclaw.backend.module.ai.model.task.client.ClientAiTaskRecord;
import com.dongclaw.backend.module.ai.service.billing.PointBillingRuleService;
import com.dongclaw.backend.module.ai.service.route.AiSceneRouteService;
import com.dongclaw.backend.module.assistant.model.runtime.AssistantExecutionProfile;
import com.dongclaw.backend.module.assistant.service.runtime.AssistantExecutionProfileService;
import com.dongclaw.backend.module.conversation.mapper.ChatMessageMapper;
import com.dongclaw.backend.module.conversation.model.message.ChatMessageRecord;
import com.dongclaw.backend.module.conversation.model.message.ChatMessageRole;
import com.dongclaw.backend.module.conversation.model.session.ChatSessionRecord;
import com.dongclaw.backend.module.conversation.service.ClientMessageService;
import com.dongclaw.backend.module.conversation.service.ClientSessionService;
import com.dongclaw.backend.module.skill.service.runtime.SkillExecutionContextService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ClientAiTaskCreationService {
    private final ClientAiTaskMapper taskMapper;
    private final AiModelMapper modelMapper;
    private final ChatMessageMapper messageMapper;
    private final ClientSessionService sessionService;
    private final ClientMessageService messageService;
    private final AssistantExecutionProfileService assistantProfileService;
    private final AiSceneRouteService routeService;
    private final PointBillingRuleService billingRuleService;
    private final PublicIdGenerator publicIdGenerator;
    private final TokenGenerator tokenGenerator;
    private final SkillExecutionContextService skillContextService;
    private final ClientTaskIntentResolver intentResolver;
    private final ClientTaskMediaInputService mediaInputService;

    public ClientAiTaskCreationService(
            ClientAiTaskMapper taskMapper, AiModelMapper modelMapper,
            ChatMessageMapper messageMapper, ClientSessionService sessionService,
            ClientMessageService messageService,
            AssistantExecutionProfileService assistantProfileService,
            AiSceneRouteService routeService, PointBillingRuleService billingRuleService,
            PublicIdGenerator publicIdGenerator, TokenGenerator tokenGenerator,
            SkillExecutionContextService skillContextService,
            ClientTaskIntentResolver intentResolver,
            ClientTaskMediaInputService mediaInputService) {
        this.taskMapper = taskMapper;
        this.modelMapper = modelMapper;
        this.messageMapper = messageMapper;
        this.sessionService = sessionService;
        this.messageService = messageService;
        this.assistantProfileService = assistantProfileService;
        this.routeService = routeService;
        this.billingRuleService = billingRuleService;
        this.publicIdGenerator = publicIdGenerator;
        this.tokenGenerator = tokenGenerator;
        this.skillContextService = skillContextService;
        this.intentResolver = intentResolver;
        this.mediaInputService = mediaInputService;
    }

    @Transactional
    public ClientAiTaskRecord create(
            UserPrincipal principal, CreateClientTaskRequest request, String idempotencyKey) {
        validateKey(idempotencyKey);
        final String keyHash = tokenGenerator.hash("client-task-create:" + idempotencyKey);
        final String fingerprint = requestFingerprint(request);
        final ClientAiTaskRecord replay = taskMapper.findByUserAndIdempotencyHash(
                principal.userId(), keyHash);
        if (replay != null) {
            verifyReplay(replay, fingerprint);
            return replay;
        }
        final ChatSessionRecord session = sessionService.requiredOwned(
                principal, request.sessionId());
        final ChatMessageRecord message = messageService.requiredOwned(
                principal, request.sessionId(), request.messageId());
        if (!taskMapper.findActivePublicIdsBySession(
                principal.userId(), session.publicId()).isEmpty()) {
            throw statusConflict("当前会话已有任务正在执行，请等待完成或中断后再发送");
        }
        if (message.role() != ChatMessageRole.USER) {
            throw statusConflict("只有用户消息可以创建任务");
        }
        final ClientAiTaskRecord existingSource = taskMapper.findByUserAndSourceMessage(
                principal.userId(), message.id());
        if (existingSource != null || message.taskId() != null) {
            throw statusConflict("该消息已经创建过任务");
        }
        final AssistantExecutionProfile assistant = assistantProfileService.required(
                principal.userId(), session.assistantPublicId());
        routeService.requireAssistantCapabilityRoutes(assistant.sceneCode());
        final ClientTaskIntentResolver.TaskIntent intent = intentResolver.resolve(
                message.content(), request.mediaInputs().stream()
                        .anyMatch(input -> input.mimeType().startsWith("image/")),
                assistant.sceneCode());
        final AiSceneRouteRecord route = routeService.requiredActiveBySceneCode(intent.sceneCode());
        final PointBillingRuleRecord billing = billingRuleService.requiredActiveByRuleKey(
                intent.billingRuleKey() == null
                        ? assistant.billingRuleKey() : intent.billingRuleKey());
        if (!billingMatches(intent.taskType(), route, billing)) {
            throw statusConflict("助手的场景路由与积分规则不匹配");
        }
        final AiModelRecord model = modelMapper.findById(route.primaryModelId());
        if (model == null) {
            throw new BusinessException(BusinessCode.AI_MODEL_NOT_FOUND, "任务模型不存在");
        }
        final String publicId = publicIdGenerator.generate();
        final ClientAiTaskCreation creation = new ClientAiTaskCreation(
                publicId, principal.userId(), session.id(), message.id(),
                officialRoleVersionId(assistant), customRoleVersionId(assistant),
                assistant.assistantCode(), assistant.assistantKind().name(),
                assistant.assistantPublicId(), intent.taskType(), intent.inputType(),
                request.localWorkspaceEnabled(), model.connectionVersionId(), model.id(),
                route.id(), billing.id(), keyHash, fingerprint, RequestContext.requestId());
        if (taskMapper.insert(creation) != 1) {
            final ClientAiTaskRecord concurrent = taskMapper.findByUserAndIdempotencyHash(
                    principal.userId(), keyHash);
            if (concurrent == null) {
                throw new IllegalStateException("客户端 AI 任务写入异常");
            }
            verifyReplay(concurrent, fingerprint);
            return concurrent;
        }
        final ClientAiTaskRecord created = required(principal.userId(), publicId);
        mediaInputService.store(created.id(), request.mediaInputs());
        skillContextService.snapshot(created.id(), principal.userId(), assistant);
        if (messageMapper.attachTask(message.id(), created.id()) != 1) {
            throw statusConflict("该消息已经关联其他任务");
        }
        return required(principal.userId(), publicId);
    }

    private boolean billingMatches(
            String taskType,
            AiSceneRouteRecord route,
            PointBillingRuleRecord billing) {
        if (route.sceneCode().equals(billing.sceneCode())) {
            return true;
        }
        if ("IMAGE_GENERATION".equals(taskType)) {
            return route.requiredCapability() == AiSceneCapability.IMAGE_GENERATION
                    && "IMAGE_GENERATION".equals(billing.sceneCode());
        }
        if ("VIDEO_GENERATION".equals(taskType)) {
            return route.requiredCapability() == AiSceneCapability.VIDEO_GENERATION
                    && "VIDEO_GENERATION".equals(billing.sceneCode());
        }
        return false;
    }

    private void verifyReplay(ClientAiTaskRecord task, String fingerprint) {
        if (!fingerprint.equals(task.requestFingerprint())) {
            throw new BusinessException(BusinessCode.COMMON_IDEMPOTENCY_CONFLICT,
                    "相同 Idempotency-Key 已用于不同任务创建请求");
        }
    }

    private ClientAiTaskRecord required(long userId, String taskId) {
        final ClientAiTaskRecord task = taskMapper.findByUserAndPublicId(userId, taskId);
        if (task == null) {
            throw new BusinessException(BusinessCode.AI_TASK_NOT_FOUND, "AI 任务不存在");
        }
        return task;
    }

    private Long officialRoleVersionId(AssistantExecutionProfile assistant) {
        return assistant.assistantKind() == AssistantExecutionProfile.AssistantKind.OFFICIAL
                ? assistant.roleVersionId() : null;
    }

    private Long customRoleVersionId(AssistantExecutionProfile assistant) {
        return assistant.assistantKind() == AssistantExecutionProfile.AssistantKind.CUSTOM
                ? assistant.roleVersionId() : null;
    }

    private String requestFingerprint(CreateClientTaskRequest request) {
        final StringBuilder source = new StringBuilder()
                .append(request.sessionId()).append(':').append(request.messageId())
                .append(':').append(request.localWorkspaceEnabled());
        request.mediaInputs().forEach(input -> source.append(':')
                .append(input.materialId()).append(':')
                .append(tokenGenerator.hash(input.dataBase64())));
        return tokenGenerator.hash(source.toString());
    }

    private void validateKey(String value) {
        if (value == null || value.isBlank() || value.length() > 128) {
            throw new BusinessException(BusinessCode.COMMON_VALIDATION_FAILED,
                    "Idempotency-Key 长度必须在 1 到 128 之间");
        }
    }

    private BusinessException statusConflict(String message) {
        return new BusinessException(BusinessCode.AI_TASK_STATUS_CONFLICT, message);
    }
}
