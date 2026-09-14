package com.dongclaw.backend.module.ai.service.task.client;

import com.dongclaw.backend.module.ai.model.connection.AiConnectionRecord;
import com.dongclaw.backend.module.ai.model.model.AiModelRecord;
import com.dongclaw.backend.module.ai.model.task.client.ClientAiTaskRecord;
import com.dongclaw.backend.module.ai.provider.AiProviderCommunicationException;
import com.dongclaw.backend.module.ai.provider.AiProviderResponseException;
import com.dongclaw.backend.module.ai.service.generation.AiTextProviderService;
import com.dongclaw.backend.module.ai.service.task.client.budget.ClientTaskPointBudget;
import com.dongclaw.backend.module.ai.service.task.client.budget.ClientTaskPointBudgetExceededException;
import com.dongclaw.backend.module.ai.service.task.client.budget.ClientTaskPointBudgetGuard;
import com.dongclaw.backend.module.local.service.ClientLocalActionService;
import com.dongclaw.backend.module.local.service.PortableArtifactPlanService;
import com.dongclaw.backend.module.skill.service.runtime.SkillExecutionContextService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
class ClientLocalContinuationGenerationService {

    private static final Logger LOGGER = LoggerFactory.getLogger(
            ClientLocalContinuationGenerationService.class);
    private final AiTextProviderService textProviderService;
    private final SkillExecutionContextService skillContextService;
    private final ClientTaskDeliveryPreferenceService deliveryPreferenceService;
    private final PortableArtifactPlanService artifactPlanService;
    private final ClientTaskPointBudgetGuard pointBudgetGuard;
    private final ClientTaskStreamService streamService;

    ClientLocalContinuationGenerationService(
            AiTextProviderService textProviderService,
            SkillExecutionContextService skillContextService,
            ClientTaskDeliveryPreferenceService deliveryPreferenceService,
            PortableArtifactPlanService artifactPlanService,
            ClientTaskPointBudgetGuard pointBudgetGuard,
            ClientTaskStreamService streamService) {
        this.textProviderService = textProviderService;
        this.skillContextService = skillContextService;
        this.deliveryPreferenceService = deliveryPreferenceService;
        this.artifactPlanService = artifactPlanService;
        this.pointBudgetGuard = pointBudgetGuard;
        this.streamService = streamService;
    }

    ClientTaskAttemptOutcome generate(
            ClientAiTaskRecord task, AiModelRecord model, AiConnectionRecord connection,
            ClientLocalActionService.ContinuationContext context, int timeoutMs,
            int maximumOutputUnits,
            Optional<PortableArtifactPlanService.Intent> artifactIntent) {
        final long startedNanos = System.nanoTime();
        streamService.begin(task.publicId());
        try {
            final String baseInstruction = deliveryPreferenceService.appendTo(
                    task.userId(), skillContextService.appendTo(
                            task.id(), task.assistantRoleInstruction()));
            final String instruction = instruction(baseInstruction, artifactIntent);
            final String content = "用户原始请求：\n" + task.sourceMessageContent()
                    + "\n\n动作前草稿：\n" + context.batch().assistantDraft()
                    + "\n\n本地动作真实结果：\n" + context.resultContext();
            final ClientTaskPointBudget budget = pointBudgetGuard.open(
                    task, instruction, content,
                    context.batch().firstInputUnits(), context.batch().firstOutputUnits());
            return ClientTaskAttemptOutcome.succeeded(textProviderService.generateStreaming(
                    model, connection, instruction, content, maximumOutputUnits, timeoutMs,
                    chunk -> budget.accept(chunk,
                            accepted -> streamService.append(task.publicId(), accepted))));
        } catch (ClientTaskPointBudgetExceededException exception) {
            return ClientTaskAttemptOutcome.budgetStopped(new ClientTaskAttemptOutcome.BudgetStop(
                    streamService.snapshot(task.publicId()).text(), exception.billablePoints(),
                    exception.estimatedInputUnits(), exception.estimatedOutputUnits(),
                    elapsedMillis(startedNanos)));
        } catch (AiProviderResponseException exception) {
            return ClientTaskAttemptOutcome.failed(new ClientTaskAttemptOutcome.Failure(
                    exception.resultCode(), exception.getMessage(), exception.retryable(),
                    elapsedMillis(startedNanos)));
        } catch (AiProviderCommunicationException exception) {
            return ClientTaskAttemptOutcome.failed(new ClientTaskAttemptOutcome.Failure(
                    "AI_PROVIDER_COMMUNICATION_FAILED", "AI 服务通信失败", true,
                    elapsedMillis(startedNanos)));
        } catch (RuntimeException exception) {
            LOGGER.error("AI local continuation failed taskId={}", task.publicId(), exception);
            return ClientTaskAttemptOutcome.failed(new ClientTaskAttemptOutcome.Failure(
                    "AI_PROVIDER_EXECUTION_FAILED", "AI 服务执行失败", false,
                    elapsedMillis(startedNanos)));
        } finally {
            streamService.finish(task.publicId());
        }
    }

    private String instruction(String base, Optional<PortableArtifactPlanService.Intent> intent) {
        return intent.map(value -> artifactPlanService.systemInstruction(base, value)
                        + "\n本地只读动作已经执行。成果内容必须严格依据下面的真实执行结果；"
                        + "不得声称无法访问已经成功返回的目录或文件。")
                .orElse(base + "\n本地只读动作已经执行。请根据真实执行结果给出最终中文回复，"
                        + "不要再返回 JSON 或请求新的本地动作；失败时必须明确说明失败。");
    }

    private long elapsedMillis(long startedNanos) {
        return java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(
                System.nanoTime() - startedNanos);
    }
}
