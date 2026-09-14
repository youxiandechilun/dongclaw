package com.dongclaw.backend.module.ai.service.task.client;

import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.web.UserPrincipal;
import com.dongclaw.backend.module.ai.mapper.AiConnectionMapper;
import com.dongclaw.backend.module.ai.mapper.AiModelMapper;
import com.dongclaw.backend.module.ai.model.connection.AiConnectionRecord;
import com.dongclaw.backend.module.ai.model.model.AiModelRecord;
import com.dongclaw.backend.module.ai.model.task.client.ClientAiTaskRecord;
import com.dongclaw.backend.module.ai.provider.AiProviderCommunicationException;
import com.dongclaw.backend.module.ai.provider.AiProviderResponseException;
import com.dongclaw.backend.module.ai.provider.model.AiTextGenerationResult;
import com.dongclaw.backend.module.ai.service.generation.AiTextProviderService;
import com.dongclaw.backend.module.ai.service.task.client.budget.ClientTaskPointBudget;
import com.dongclaw.backend.module.ai.service.task.client.budget.ClientTaskPointBudgetExceededException;
import com.dongclaw.backend.module.ai.service.task.client.budget.ClientTaskPointBudgetGuard;
import com.dongclaw.backend.module.ai.service.web.WebResearchService;
import com.dongclaw.backend.module.local.model.ClientLocalActions;
import com.dongclaw.backend.module.local.service.ClientLocalActionService;
import com.dongclaw.backend.module.local.service.PortableArtifactPlanService;
import com.dongclaw.backend.module.local.service.WorkspaceActionPlanService;
import com.dongclaw.backend.module.conversation.service.context.ClientSessionContextService;
import com.dongclaw.backend.module.skill.service.runtime.SkillExecutionContextService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Optional;
@Service
public class ClientAiTaskExecutionService {
    private static final Logger LOGGER = LoggerFactory.getLogger(
            ClientAiTaskExecutionService.class);
    private final ClientAiTaskLifecycleService lifecycleService;
    private final AiModelMapper modelMapper;
    private final AiConnectionMapper connectionMapper;
    private final AiTextProviderService textProviderService;
    private final WorkspaceActionPlanService planService;
    private final PortableArtifactPlanService artifactPlanService;
    private final ClientLocalActionService localActionService;
    private final SkillExecutionContextService skillContextService;
    private final ClientTaskDeliveryPreferenceService deliveryPreferenceService;
    private final ClientMultimodalTaskExecutionService multimodalExecutionService;
    private final ClientTaskStreamService streamService;
    private final ClientSessionContextService contextService;
    private final ClientTaskPointBudgetGuard pointBudgetGuard;
    private final WebResearchService webResearchService;
    private final ClientLocalContinuationGenerationService continuationService;

    public ClientAiTaskExecutionService(
            ClientAiTaskLifecycleService lifecycleService, AiModelMapper modelMapper,
            AiConnectionMapper connectionMapper,
            AiTextProviderService textProviderService,
            WorkspaceActionPlanService planService,
            PortableArtifactPlanService artifactPlanService,
            ClientLocalActionService localActionService,
            SkillExecutionContextService skillContextService,
            ClientTaskDeliveryPreferenceService deliveryPreferenceService,
            ClientMultimodalTaskExecutionService multimodalExecutionService,
            ClientTaskStreamService streamService,
            ClientSessionContextService contextService,
            ClientTaskPointBudgetGuard pointBudgetGuard,
            WebResearchService webResearchService,
            ClientLocalContinuationGenerationService continuationService) {
        this.lifecycleService = lifecycleService;
        this.modelMapper = modelMapper;
        this.connectionMapper = connectionMapper;
        this.textProviderService = textProviderService;
        this.planService = planService;
        this.artifactPlanService = artifactPlanService;
        this.localActionService = localActionService;
        this.skillContextService = skillContextService;
        this.deliveryPreferenceService = deliveryPreferenceService;
        this.multimodalExecutionService = multimodalExecutionService;
        this.streamService = streamService;
        this.contextService = contextService;
        this.pointBudgetGuard = pointBudgetGuard;
        this.webResearchService = webResearchService;
        this.continuationService = continuationService;
    }
    public void execute(UserPrincipal principal, String taskId) {
        final Optional<ClientAiTaskRecord> started = lifecycleService.start(
                principal.userId(), taskId);
        if (started.isEmpty()) {
            return;
        }
        final ClientAiTaskRecord task = started.orElseThrow();
        final long deadlineNanos = System.nanoTime()
                + Duration.ofSeconds(task.taskTimeoutSeconds()).toNanos();
        if (!"TEXT".equals(task.taskType())) {
            multimodalExecutionService.execute(task, deadlineNanos);
            return;
        }
        final int attemptLimit = Math.addExact(task.maximumRetries(), 1);
        for (int attemptNumber = 1; attemptNumber <= attemptLimit; attemptNumber++) {
            if (lifecycleService.isCancelled(task.userId(), task.publicId())) {
                return;
            }
            final Optional<PortableArtifactPlanService.Intent> artifactIntent =
                    task.localWorkspaceEnabled()
                            ? artifactPlanService.detect(task.sourceMessageContent())
                            : Optional.empty();
            final boolean workspacePlanRequested = task.localWorkspaceEnabled()
                    && planService.requested(task.sourceMessageContent());
            final long stageId = lifecycleService.startStage(
                    task, attemptNumber,
                    workspacePlanRequested ? "LOCAL_ACTION_PLAN"
                            : artifactIntent.isPresent() ? "ARTIFACT_CONTENT" : "TEXT_GENERATION");
            final long modelId = selectModelId(task, attemptNumber);
            final AiModelRecord model = modelMapper.findById(modelId);
            if (model == null) {
                lifecycleService.fail(task, stageId, null, null,
                        "AI_MODEL_NOT_FOUND", "任务执行模型不存在", null);
                return;
            }
            final AiConnectionRecord connection = connectionMapper.findById(
                    model.connectionVersionId());
            if (connection == null) {
                lifecycleService.fail(task, stageId, model, null,
                        "AI_CONNECTION_NOT_FOUND", "任务执行连接不存在", null);
                return;
            }
            final int remainingTimeoutMs = remainingTimeoutMs(deadlineNanos);
            if (remainingTimeoutMs == 0) {
                lifecycleService.fail(task, stageId, model, connection,
                        "AI_TASK_TIMEOUT", "AI 任务执行超时", null);
                return;
            }
            final ClientTaskAttemptOutcome result = callProvider(
                    task, model, connection, remainingTimeoutMs, attemptNumber,
                    artifactIntent, workspacePlanRequested);
            if (lifecycleService.isCancelled(task.userId(), task.publicId())) {
                return;
            }
            if (result.generation() != null) {
                completeOrQueue(
                        task, stageId, attemptNumber, model, connection,
                        result.generation(), artifactIntent, workspacePlanRequested);
                return;
            }
            if (result.budgetStop() != null) {
                completeBudgetStop(task, stageId, model, connection, result.budgetStop());
                return;
            }
            final ClientTaskAttemptOutcome.Failure failure = result.failure();
            final boolean retry = failure.retryable()
                    && attemptNumber < attemptLimit
                    && remainingTimeoutMs(deadlineNanos) > 0;
            if (retry) {
                lifecycleService.recordFailedAttempt(
                        task, stageId, model, connection,
                        failure.code(), failure.latencyMs());
                continue;
            }
            final boolean timedOut = failure.retryable()
                    && remainingTimeoutMs(deadlineNanos) == 0;
            completeFailed(task, stageId, model, connection,
                    timedOut ? "AI_TASK_TIMEOUT" : failure.code(),
                    timedOut ? "AI 任务执行超时" : failure.message(),
                    failure.latencyMs());
            return;
        }
    }
    public void completeLocal(
            UserPrincipal principal, String taskId,
            ClientLocalActions.CompleteRequest request) {
        continueLocal(acceptLocal(principal, taskId, request));
    }
    public ClientLocalActionService.ContinuationContext acceptLocal(
            UserPrincipal principal, String taskId,
            ClientLocalActions.CompleteRequest request) {
        return localActionService.accept(principal, taskId, request);
    }
    public void continueLocal(ClientLocalActionService.ContinuationContext context) {
        final ClientAiTaskRecord task = context.task();
        if (context.directCompletionMessage() != null) {
            lifecycleService.completeLocalDirect(task, context.directCompletionMessage(),
                    context.batch().firstInputUnits(),
                    context.batch().firstOutputUnits(), context.localSucceeded());
            localActionService.finish(context.batch().id(), context.localSucceeded());
            return;
        }
        final long stageId = lifecycleService.startAttempt(
                task, Math.addExact(task.attemptNumber(), 2));
        final AiModelRecord model = modelMapper.findById(task.modelId());
        final AiConnectionRecord connection = model == null ? null
                : connectionMapper.findById(model.connectionVersionId());
        if (model == null || connection == null) {
            lifecycleService.fail(task, stageId, model, connection,
                    "AI_LOCAL_CONTINUATION_UNAVAILABLE",
                    "本地动作完成后无法继续生成回复", null);
            localActionService.finish(context.batch().id(), false);
            return;
        }
        final int continuationTimeoutMs = (int) Math.min(
                Integer.MAX_VALUE, (long) task.taskTimeoutSeconds() * 1_000L);
        final Optional<PortableArtifactPlanService.Intent> artifactIntent =
                task.localWorkspaceEnabled()
                        ? artifactPlanService.detect(task.sourceMessageContent())
                        : Optional.empty();
        final ClientTaskAttemptOutcome result = continuationService.generate(
                task, model, connection, context, continuationTimeoutMs,
                maximumOutputUnits(model), artifactIntent);
        if (result.budgetStop() != null) {
            completeBudgetStop(task, stageId, model, connection, result.budgetStop());
            localActionService.finish(context.batch().id(), false);
            return;
        }
        if (result.generation() == null) {
            final ClientTaskAttemptOutcome.Failure failure = result.failure();
            lifecycleService.fail(task, stageId, model, connection,
                    failure.code(), failure.message(), failure.latencyMs());
            localActionService.finish(context.batch().id(), false);
            return;
        }
        if (artifactIntent.isPresent()) {
            try {
                final ClientLocalActions.Plan plan = artifactPlanService.plan(
                        artifactIntent.orElseThrow(), result.generation().text());
                localActionService.finish(context.batch().id(), context.localSucceeded());
                localActionService.queueAfterLocal(
                        task, plan, stageId, Math.addExact(task.attemptNumber(), 3),
                        model, connection, result.generation(),
                        context.batch().firstInputUnits(), context.batch().firstOutputUnits());
            } catch (BusinessException exception) {
                completeFailed(task, stageId, model, connection,
                        exception.code(), exception.getMessage(), result.generation().latencyMs());
                localActionService.finish(context.batch().id(), false);
            }
            return;
        }
        lifecycleService.completeLocal(task, stageId, model, connection,
                result.generation(), context.batch().firstInputUnits(),
                context.batch().firstOutputUnits(), context.localSucceeded());
        localActionService.finish(context.batch().id(), context.localSucceeded());
    }
    private void completeOrQueue(
            ClientAiTaskRecord task, long stageId, int generationStageNumber,
            AiModelRecord model,
            AiConnectionRecord connection, AiTextGenerationResult generation,
            Optional<PortableArtifactPlanService.Intent> artifactIntent,
            boolean workspacePlanRequested) {
        if (artifactIntent.isEmpty() && !workspacePlanRequested) {
            completeSucceeded(task, stageId, model, connection, generation);
            return;
        }
        try {
            final ClientLocalActions.Plan plan = workspacePlanRequested
                    ? planService.parse(generation.text())
                    : artifactPlanService.plan(artifactIntent.orElseThrow(), generation.text());
            if (plan.actions().isEmpty()) {
                completeSucceeded(task, stageId, model, connection,
                        withText(generation, plan.reply()));
                return;
            }
            localActionService.queue(
                    task, plan, stageId, Math.addExact(generationStageNumber, 1),
                    model, connection, generation);
        } catch (BusinessException exception) {
            completeFailed(task, stageId, model, connection,
                    exception.code(), exception.getMessage(), generation.latencyMs());
        }
    }

    private void completeSucceeded(
            ClientAiTaskRecord task, long stageId, AiModelRecord model,
            AiConnectionRecord connection, AiTextGenerationResult result) {
        try {
            lifecycleService.succeed(task, stageId, model, connection, result);
        } catch (BusinessException exception) {
            if (!lifecycleService.isCancelled(task.userId(), task.publicId())) {
                throw exception;
            }
        }
    }

    private void completeFailed(
            ClientAiTaskRecord task, long stageId, AiModelRecord model,
            AiConnectionRecord connection, String code, String message, Long latencyMs) {
        try {
            lifecycleService.fail(
                    task, stageId, model, connection, code, message, latencyMs);
        } catch (BusinessException exception) {
            if (!lifecycleService.isCancelled(task.userId(), task.publicId())) {
                throw exception;
            }
        }
    }

    private ClientTaskAttemptOutcome callProvider(
            ClientAiTaskRecord task, AiModelRecord model, AiConnectionRecord connection,
            int remainingTimeoutMs, int attemptNumber,
            Optional<PortableArtifactPlanService.Intent> artifactIntent,
            boolean workspacePlanRequested) {
        final long startedNanos = System.nanoTime();
        streamService.begin(task.publicId());
        try {
            String prompt = contextService.prompt(
                    task.userId(), task.sessionPublicId());
            String instruction = initialInstruction(
                    task, artifactIntent, workspacePlanRequested);
            if (!workspacePlanRequested) {
                final WebResearchService.ResearchContext web = webResearchService.research(
                        task.sourceMessageContent());
                instruction += web.instructionSuffix();
                prompt += web.promptSuffix();
            }
            final ClientTaskPointBudget budget = pointBudgetGuard.open(
                    task, instruction, prompt);
            final AiTextGenerationResult result = textProviderService.generateStreaming(
                    model, connection, instruction, prompt,
                    maximumOutputUnits(model), remainingTimeoutMs,
                    artifactIntent.isPresent() || workspacePlanRequested
                            ? chunk -> budget.accept(chunk, ignored -> { })
                            : chunk -> budget.accept(chunk,
                            accepted -> streamService.append(task.publicId(), accepted)));
            return ClientTaskAttemptOutcome.succeeded(result);
        } catch (ClientTaskPointBudgetExceededException exception) {
            return ClientTaskAttemptOutcome.budgetStopped(
                    new ClientTaskAttemptOutcome.BudgetStop(
                    streamService.snapshot(task.publicId()).text(),
                    exception.billablePoints(), exception.estimatedInputUnits(),
                    exception.estimatedOutputUnits(), elapsedMillis(startedNanos)));
        } catch (AiProviderResponseException exception) {
            return ClientTaskAttemptOutcome.failed(new ClientTaskAttemptOutcome.Failure(
                    exception.resultCode(), exception.getMessage(), exception.retryable(),
                    elapsedMillis(startedNanos)));
        } catch (AiProviderCommunicationException exception) {
            return ClientTaskAttemptOutcome.failed(new ClientTaskAttemptOutcome.Failure(
                    "AI_PROVIDER_COMMUNICATION_FAILED", "AI 服务通信失败", true,
                    elapsedMillis(startedNanos)));
        } catch (BusinessException exception) {
            return ClientTaskAttemptOutcome.failed(new ClientTaskAttemptOutcome.Failure(
                    exception.code(), "AI 服务执行配置不可用", false,
                    elapsedMillis(startedNanos)));
        } catch (RuntimeException exception) {
            LOGGER.error("AI provider execution failed taskId={} attempt={}",
                    task.publicId(), attemptNumber, exception);
            return ClientTaskAttemptOutcome.failed(new ClientTaskAttemptOutcome.Failure(
                    "AI_PROVIDER_EXECUTION_FAILED", "AI 服务执行失败", false,
                    elapsedMillis(startedNanos)));
        } finally {
            streamService.finish(task.publicId());
        }
    }

    private String initialInstruction(
            ClientAiTaskRecord task,
            Optional<PortableArtifactPlanService.Intent> artifactIntent,
            boolean workspacePlanRequested) {
        final String withSkills = skillContextService.appendTo(
                task.id(), task.assistantRoleInstruction());
        final String withDelivery = deliveryPreferenceService.appendTo(
                task.userId(), withSkills);
        if (!task.localWorkspaceEnabled()) {
            return withDelivery;
        }
        if (workspacePlanRequested) return planService.systemInstruction(withDelivery);
        return artifactIntent.isPresent()
                ? artifactPlanService.systemInstruction(withDelivery, artifactIntent.orElseThrow())
                : withDelivery;
    }
    private AiTextGenerationResult withText(
            AiTextGenerationResult source, String text) {
        return new AiTextGenerationResult(
                source.providerRequestId(), text, source.usage(), source.latencyMs());
    }
    private long selectModelId(ClientAiTaskRecord task, int attemptNumber) {
        if (attemptNumber > 1 && task.fallbackModelId() != null) {
            return task.fallbackModelId();
        }
        return task.modelId();
    }
    private int maximumOutputUnits(AiModelRecord model) {
        final long value = model.maximumOutputUnits() == null
                ? 2_048 : model.maximumOutputUnits();
        return (int) Math.max(1, Math.min(value, Integer.MAX_VALUE));
    }
    private int remainingTimeoutMs(long deadlineNanos) {
        final long remainingNanos = deadlineNanos - System.nanoTime();
        if (remainingNanos <= 0) {
            return 0;
        }
        final long roundedUpMillis = 1 + (remainingNanos - 1) / 1_000_000;
        return (int) Math.min(Integer.MAX_VALUE, roundedUpMillis);
    }
    private long elapsedMillis(long startedNanos) {
        return Math.max(0, Duration.ofNanos(System.nanoTime() - startedNanos).toMillis());
    }
    private void completeBudgetStop(
            ClientAiTaskRecord task, long stageId, AiModelRecord model,
            AiConnectionRecord connection, ClientTaskAttemptOutcome.BudgetStop stop) {
        lifecycleService.stopForPointBudget(
                task, stageId, model, connection, stop.partialText(),
                stop.estimatedInputUnits(), stop.estimatedOutputUnits(),
                stop.billablePoints(), stop.latencyMs());
    }

}
