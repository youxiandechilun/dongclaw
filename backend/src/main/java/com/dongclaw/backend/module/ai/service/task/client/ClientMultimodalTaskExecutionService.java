package com.dongclaw.backend.module.ai.service.task.client;

import com.dongclaw.backend.module.ai.mapper.AiConnectionMapper;
import com.dongclaw.backend.module.ai.mapper.AiModelMapper;
import com.dongclaw.backend.module.ai.model.connection.AiConnectionRecord;
import com.dongclaw.backend.module.ai.model.model.AiModelRecord;
import com.dongclaw.backend.module.ai.model.route.AssistantCapabilityRouteCatalog;
import com.dongclaw.backend.module.ai.model.route.AiSceneRouteRecord;
import com.dongclaw.backend.module.ai.model.task.client.ClientAiTaskRecord;
import com.dongclaw.backend.module.ai.model.task.client.ClientTaskMediaInputRecord;
import com.dongclaw.backend.module.ai.provider.AiProviderCommunicationException;
import com.dongclaw.backend.module.ai.provider.AiProviderResponseException;
import com.dongclaw.backend.module.ai.provider.model.AiMediaGenerationResult;
import com.dongclaw.backend.module.ai.provider.model.AiProviderUsage;
import com.dongclaw.backend.module.ai.provider.model.AiTextGenerationResult;
import com.dongclaw.backend.module.ai.service.generation.AiMediaProviderService;
import com.dongclaw.backend.module.ai.service.generation.AiTextProviderService;
import com.dongclaw.backend.module.ai.service.task.client.budget.ClientTaskPointBudget;
import com.dongclaw.backend.module.ai.service.task.client.budget.ClientTaskPointBudgetExceededException;
import com.dongclaw.backend.module.ai.service.task.client.budget.ClientTaskPointBudgetGuard;
import com.dongclaw.backend.module.ai.service.route.AiSceneRouteService;
import com.dongclaw.backend.module.conversation.service.context.ClientSessionContextService;
import com.dongclaw.backend.module.skill.service.runtime.SkillExecutionContextService;
import com.dongclaw.backend.module.local.model.ClientLocalActions;
import com.dongclaw.backend.module.local.service.ArtifactFileNameService;
import com.dongclaw.backend.module.local.service.ClientLocalActionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@Service
public class ClientMultimodalTaskExecutionService {

    private static final Logger LOGGER = LoggerFactory.getLogger(
            ClientMultimodalTaskExecutionService.class);
    private final ClientAiTaskLifecycleService lifecycleService;
    private final ClientTaskMediaInputService mediaInputService;
    private final AiSceneRouteService routeService;
    private final AiModelMapper modelMapper;
    private final AiConnectionMapper connectionMapper;
    private final AiMediaProviderService mediaProviderService;
    private final AiTextProviderService textProviderService;
    private final SkillExecutionContextService skillContextService;
    private final ClientTaskDeliveryPreferenceService deliveryPreferenceService;
    private final ClientTaskStreamService streamService;
    private final ClientSessionContextService contextService;
    private final ClientTaskPointBudgetGuard pointBudgetGuard;
    private final ClientLocalActionService localActionService;
    private final ClientVideoProductionPlanService videoProductionPlanService;
    private final ArtifactFileNameService fileNameService;

    public ClientMultimodalTaskExecutionService(
            ClientAiTaskLifecycleService lifecycleService,
            ClientTaskMediaInputService mediaInputService,
            AiSceneRouteService routeService,
            AiModelMapper modelMapper,
            AiConnectionMapper connectionMapper,
            AiMediaProviderService mediaProviderService,
            AiTextProviderService textProviderService,
            SkillExecutionContextService skillContextService,
            ClientTaskDeliveryPreferenceService deliveryPreferenceService,
            ClientTaskStreamService streamService,
            ClientSessionContextService contextService,
            ClientTaskPointBudgetGuard pointBudgetGuard,
            ClientLocalActionService localActionService,
            ClientVideoProductionPlanService videoProductionPlanService,
            ArtifactFileNameService fileNameService) {
        this.lifecycleService = lifecycleService;
        this.mediaInputService = mediaInputService;
        this.routeService = routeService;
        this.modelMapper = modelMapper;
        this.connectionMapper = connectionMapper;
        this.mediaProviderService = mediaProviderService;
        this.textProviderService = textProviderService;
        this.skillContextService = skillContextService;
        this.deliveryPreferenceService = deliveryPreferenceService;
        this.streamService = streamService;
        this.contextService = contextService;
        this.pointBudgetGuard = pointBudgetGuard;
        this.localActionService = localActionService;
        this.videoProductionPlanService = videoProductionPlanService;
        this.fileNameService = fileNameService;
    }

    public void execute(ClientAiTaskRecord task, long deadlineNanos) {
        switch (task.taskType()) {
            case "VISION_TEXT" -> executeVisionText(task, deadlineNanos);
            case "IMAGE_GENERATION" -> executeMedia(task, deadlineNanos, false);
            case "VIDEO_GENERATION" -> executeMedia(task, deadlineNanos, true);
            default -> throw new IllegalArgumentException("未知多模态任务类型");
        }
    }

    private void executeVisionText(ClientAiTaskRecord task, long deadlineNanos) {
        long stageId = 0;
        AiModelRecord stageModel = null;
        AiConnectionRecord stageConnection = null;
        try {
            final List<ClientTaskMediaInputRecord> inputs = mediaInputService.active(task.id());
            final List<String> images = imageDataUrls(inputs);
            final ModelContext vision = context(
                    AssistantCapabilityRouteCatalog.imageUnderstanding(baseScene(task)));
            stageModel = vision.model();
            stageConnection = vision.connection();
            stageId = lifecycleService.startStage(task, 1, "IMAGE_UNDERSTANDING");
            final AiTextGenerationResult understood = mediaProviderService.understand(
                    vision.model(), vision.connection(), visionPrompt(task), images,
                    maximumOutputUnits(vision.model()), remainingTimeoutMs(deadlineNanos));
            lifecycleService.recordSuccessfulAttempt(
                    task, stageId, vision.model(), vision.connection(), understood);

            stageId = lifecycleService.startStage(task, 2, "PROMPT_REASONING");
            final ModelContext text = context(baseScene(task));
            stageModel = text.model();
            stageConnection = text.connection();
            streamService.begin(task.publicId());
            final AiTextGenerationResult answer;
            try {
                final String contextualContent = contextService.prompt(
                        task.userId(), task.sessionPublicId())
                        + "\n\n当前消息所附图片的识别结果：\n" + understood.text();
                final String taskInstruction = instruction(task);
                final ClientTaskPointBudget budget = pointBudgetGuard.open(
                        task, taskInstruction, contextualContent,
                        understood.usage().inputUnits(), understood.usage().outputUnits());
                answer = textProviderService.generateStreaming(
                        text.model(), text.connection(), taskInstruction,
                        contextualContent, maximumOutputUnits(text.model()),
                        remainingTimeoutMs(deadlineNanos),
                        chunk -> budget.accept(chunk,
                                accepted -> streamService.append(task.publicId(), accepted)));
            } finally {
                streamService.finish(task.publicId());
            }
            lifecycleService.succeedWithPriorUsage(
                    task, stageId, text.model(), text.connection(), answer,
                    understood.usage().inputUnits(), understood.usage().outputUnits());
            mediaInputService.clear(task.id());
        } catch (ClientTaskPointBudgetExceededException exception) {
            final ClientTaskStreamService.Snapshot snapshot = streamService.snapshot(
                    task.publicId());
            lifecycleService.stopForPointBudget(
                    task, stageId, stageModel, stageConnection, snapshot.text(),
                    exception.estimatedInputUnits(), exception.estimatedOutputUnits(),
                    exception.billablePoints(), null);
        } catch (RuntimeException exception) {
            fail(task, stageId, stageModel, stageConnection, exception);
        }
    }

    private void executeMedia(
            ClientAiTaskRecord task, long deadlineNanos, boolean video) {
        long stageId = 0;
        AiModelRecord stageModel = null;
        AiConnectionRecord stageConnection = null;
        try {
            final List<ClientTaskMediaInputRecord> inputs = mediaInputService.active(task.id());
            final List<String> images = imageDataUrls(inputs);
            final String prompt = task.sourceMessageContent();
            final int generationStageNumber = 1;
            stageId = lifecycleService.startStage(
                    task, generationStageNumber,
                    video ? "VIDEO_GENERATION" : "IMAGE_GENERATION");
            final ModelContext media = context(task.modelId());
            stageModel = media.model();
            stageConnection = media.connection();
            if (video && videoProductionPlanService.required(prompt, inputs)) {
                final List<AiMediaGenerationResult> generated = new ArrayList<>();
                for (ClientVideoProductionPlanService.ClipRequest clip
                        : videoProductionPlanService.clipRequests(prompt)) {
                    generated.add(mediaProviderService.generateVideo(
                            media.model(), media.connection(), clip.prompt(), images,
                            clip.durationSeconds(), remainingTimeoutMs(deadlineNanos)));
                }
                final AiMediaGenerationResult last = generated.getLast();
                localActionService.queue(
                        task, videoProductionPlan(prompt, inputs, generated), stageId,
                        Math.addExact(generationStageNumber, 1),
                        media.model(), media.connection(), new AiTextGenerationResult(
                                last.providerRequestId(), "长视频已完成分镜生成，"
                                        + "正在授权 U 盘内剪辑、配乐并核验成片。",
                                new AiProviderUsage(null, null), last.latencyMs()));
            } else {
                final AiMediaGenerationResult generated = video
                        ? mediaProviderService.generateVideo(
                        media.model(), media.connection(), prompt, images,
                        ClientVideoDurationParser.requestedSeconds(prompt),
                        remainingTimeoutMs(deadlineNanos))
                        : mediaProviderService.generateImage(
                        media.model(), media.connection(), prompt, images,
                        remainingTimeoutMs(deadlineNanos));
                localActionService.queue(
                        task, mediaPlan(prompt, generated, video), stageId,
                        Math.addExact(generationStageNumber, 1),
                        media.model(), media.connection(), asMessage(generated, video));
            }
            mediaInputService.clear(task.id());
        } catch (RuntimeException exception) {
            fail(task, stageId, stageModel, stageConnection, exception);
        }
    }

    private List<String> imageDataUrls(List<ClientTaskMediaInputRecord> inputs) {
        return inputs.stream().filter(item -> item.mimeType().startsWith("image/"))
                .map(ClientTaskMediaInputRecord::dataUrl).toList();
    }

    private ModelContext context(String sceneCode) {
        final AiSceneRouteRecord route = routeService.requiredActiveBySceneCode(sceneCode);
        return context(route.primaryModelId());
    }

    private String baseScene(ClientAiTaskRecord task) {
        return AssistantCapabilityRouteCatalog.baseScene(task.routeSceneCode());
    }

    private ModelContext context(long modelId) {
        final AiModelRecord model = modelMapper.findById(modelId);
        if (model == null) throw new IllegalStateException("多模态任务模型不存在");
        final AiConnectionRecord connection = connectionMapper.findById(
                model.connectionVersionId());
        if (connection == null) throw new IllegalStateException("多模态任务连接不存在");
        return new ModelContext(model, connection);
    }

    private String instruction(ClientAiTaskRecord task) {
        return deliveryPreferenceService.appendTo(task.userId(),
                skillContextService.appendTo(task.id(), task.assistantRoleInstruction()));
    }

    private String visionPrompt(ClientAiTaskRecord task) {
        return "准确识别所有图片中的主体、文字、布局、颜色和关键细节。"
                + "只描述确实看见的内容，不推测。用户任务：" + task.sourceMessageContent();
    }

    private AiTextGenerationResult asMessage(
            AiMediaGenerationResult result, boolean video) {
        final String label = video ? "视频" : "图片";
        return new AiTextGenerationResult(
                result.providerRequestId(), label + "已生成：\n" + result.mediaUrl(),
                new AiProviderUsage(null, null), result.latencyMs());
    }

    private ClientLocalActions.Plan mediaPlan(
            String prompt, AiMediaGenerationResult result, boolean video) {
        final String fileName = fileNameService.mediaName(prompt, video);
        final List<String> arguments = video
                ? List.of("VIDEO", String.valueOf(
                result.durationSeconds() == null ? 5 : result.durationSeconds()))
                : List.of("IMAGE");
        return new ClientLocalActions.Plan(
                "媒体生成完成，等待 Windows 客户端保存到授权 U 盘。",
                List.of(new ClientLocalActions.Planned(
                        ClientLocalActions.Type.IMPORT_MEDIA,
                        fileName, null, result.mediaUrl(), arguments)));
    }

    private ClientLocalActions.Plan videoProductionPlan(
            String prompt,
            List<ClientTaskMediaInputRecord> inputs,
            List<AiMediaGenerationResult> generated) {
        return new ClientLocalActions.Plan(
                "镜头生成完成，等待 Windows 客户端完成自动剪辑和成果写入。",
                List.of(new ClientLocalActions.Planned(
                        ClientLocalActions.Type.PRODUCE_VIDEO,
                        fileNameService.mediaName(prompt, true), null,
                        videoProductionPlanService.serialize(prompt, inputs, generated),
                        List.of())));
    }

    private int maximumOutputUnits(AiModelRecord model) {
        final long value = model.maximumOutputUnits() == null
                ? 2_048 : model.maximumOutputUnits();
        return (int) Math.max(1, Math.min(value, Integer.MAX_VALUE));
    }

    private int remainingTimeoutMs(long deadlineNanos) {
        final long remaining = deadlineNanos - System.nanoTime();
        if (remaining <= 0) throw new IllegalStateException("AI 任务执行超时");
        return (int) Math.min(Integer.MAX_VALUE,
                Math.max(1, Duration.ofNanos(remaining).toMillis()));
    }

    private void fail(
            ClientAiTaskRecord task, long stageId, AiModelRecord model,
            AiConnectionRecord connection, RuntimeException exception) {
        final String code;
        final String message;
        if (exception instanceof AiProviderResponseException provider) {
            code = provider.resultCode();
            message = provider.getMessage();
        } else if (exception instanceof AiProviderCommunicationException) {
            code = "AI_PROVIDER_COMMUNICATION_FAILED";
            message = "AI 服务通信失败";
        } else {
            code = "AI_MULTIMODAL_EXECUTION_FAILED";
            message = exception.getMessage() == null ? "多模态任务执行失败" : exception.getMessage();
            LOGGER.error("Multimodal task failed taskId={}", task.publicId(), exception);
        }
        if (stageId == 0) {
            stageId = lifecycleService.startStage(task, 1, task.taskType());
        }
        lifecycleService.fail(task, stageId, model, connection, code, message, null);
    }

    private record ModelContext(AiModelRecord model, AiConnectionRecord connection) {
    }
}
