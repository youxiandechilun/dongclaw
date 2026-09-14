package com.dongclaw.backend.module.local.service;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.UserPrincipal;
import com.dongclaw.backend.module.ai.mapper.client.ClientAiTaskMapper;
import com.dongclaw.backend.module.ai.model.task.AiTaskStatus;
import com.dongclaw.backend.module.ai.model.task.client.ClientAiTaskRecord;
import com.dongclaw.backend.module.ai.model.task.client.ClientTaskStageCreation;
import com.dongclaw.backend.module.ai.model.connection.AiConnectionRecord;
import com.dongclaw.backend.module.ai.model.model.AiModelRecord;
import com.dongclaw.backend.module.ai.provider.model.AiTextGenerationResult;
import com.dongclaw.backend.module.ai.service.task.client.ClientAiTaskLifecycleService;
import com.dongclaw.backend.module.local.mapper.ClientLocalActionMapper;
import com.dongclaw.backend.module.local.model.ClientLocalActions;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

@Service
public class ClientLocalActionService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");
    private static final int MAX_RESULT_CONTEXT = 40_000;

    private final ClientLocalActionMapper actionMapper;
    private final ClientAiTaskMapper taskMapper;
    private final WorkspaceActionPlanService planService;
    private final PublicIdGenerator publicIdGenerator;
    private final ClientAiTaskLifecycleService lifecycleService;

    public ClientLocalActionService(
            ClientLocalActionMapper actionMapper, ClientAiTaskMapper taskMapper,
            WorkspaceActionPlanService planService, PublicIdGenerator publicIdGenerator,
            ClientAiTaskLifecycleService lifecycleService) {
        this.actionMapper = actionMapper;
        this.taskMapper = taskMapper;
        this.planService = planService;
        this.publicIdGenerator = publicIdGenerator;
        this.lifecycleService = lifecycleService;
    }

    @Transactional
    public void queue(
            ClientAiTaskRecord task, ClientLocalActions.Plan plan,
            long generationStageId, int localStageNumber, AiModelRecord model,
            AiConnectionRecord connection, AiTextGenerationResult generation) {
        queueInternal(task, plan, generationStageId, localStageNumber, model,
                connection, generation, generation.usage().inputUnits(),
                generation.usage().outputUnits());
    }

    @Transactional
    public void queueAfterLocal(
            ClientAiTaskRecord task, ClientLocalActions.Plan plan,
            long generationStageId, int localStageNumber, AiModelRecord model,
            AiConnectionRecord connection, AiTextGenerationResult generation,
            Long carriedInputUnits, Long carriedOutputUnits) {
        queueInternal(task, plan, generationStageId, localStageNumber, model,
                connection, generation, sum(carriedInputUnits, generation.usage().inputUnits()),
                sum(carriedOutputUnits, generation.usage().outputUnits()));
    }

    private void queueInternal(
            ClientAiTaskRecord task, ClientLocalActions.Plan plan,
            long generationStageId, int localStageNumber, AiModelRecord model,
            AiConnectionRecord connection, AiTextGenerationResult generation,
            Long totalInputUnits, Long totalOutputUnits) {
        lifecycleService.recordSuccessfulAttempt(
                task, generationStageId, model, connection, generation);
        final String stagePublicId = publicIdGenerator.generate();
        if (taskMapper.insertStage(new ClientTaskStageCreation(
                stagePublicId, task.id(), localStageNumber,
                "LOCAL_WORKSPACE", "RUNNING", OffsetDateTime.now(BUSINESS_ZONE))) != 1) {
            throw new IllegalStateException("本地动作阶段写入异常");
        }
        final Long stageId = taskMapper.findStageId(stagePublicId);
        if (stageId == null) {
            throw new IllegalStateException("本地动作阶段写入后不可见");
        }
        final String batchPublicId = publicIdGenerator.generate();
        if (actionMapper.insertBatch(
                batchPublicId, task.id(), stageId, plan.reply(),
                totalInputUnits, totalOutputUnits) != 1) {
            throw new IllegalStateException("本地动作批次写入异常");
        }
        final Long batchId = actionMapper.findBatchId(batchPublicId);
        if (batchId == null) {
            throw new IllegalStateException("本地动作批次写入后不可见");
        }
        int sequence = 1;
        for (ClientLocalActions.Planned action : plan.actions()) {
            if (actionMapper.insertAction(
                    publicIdGenerator.generate(), batchId, sequence++, action.type(),
                    action.path(), action.pattern(), action.content(),
                    planService.argumentsJson(action.arguments())) != 1) {
                throw new IllegalStateException("本地动作写入异常");
            }
        }
        if (taskMapper.markWaitingLocal(task.id(), task.version()) != 1) {
            throw conflict("任务状态已变化，不能等待本地动作");
        }
    }

    private Long sum(Long left, Long right) {
        if (left == null) return right;
        if (right == null) return left;
        return Math.addExact(left, right);
    }

    @Transactional(readOnly = true)
    public ClientLocalActions.Batch batch(UserPrincipal principal, String taskPublicId) {
        final ClientLocalActions.BatchRecord batch = requiredBatch(
                principal.userId(), taskPublicId);
        if (!"PENDING".equals(batch.status())) {
            throw conflict("本地动作批次已处理");
        }
        return new ClientLocalActions.Batch(
                batch.publicId(), batch.taskPublicId(), batch.sessionPublicId(),
                actionMapper.findActions(batch.id()).stream().map(this::response).toList());
    }

    @Transactional
    public ContinuationContext accept(
            UserPrincipal principal, String taskPublicId,
            ClientLocalActions.CompleteRequest request) {
        final ClientAiTaskRecord task = taskMapper.findByUserAndPublicIdForUpdate(
                principal.userId(), taskPublicId);
        if (task == null) {
            throw new BusinessException(BusinessCode.AI_TASK_NOT_FOUND, "AI 任务不存在");
        }
        if (task.status() != AiTaskStatus.WAITING_LOCAL) {
            throw conflict("当前任务没有等待本地工作区动作");
        }
        final ClientLocalActions.BatchRecord batch = requiredBatch(
                principal.userId(), taskPublicId);
        if (!batch.publicId().equals(request.batchId()) || !"PENDING".equals(batch.status())) {
            throw conflict("本地动作批次与任务状态不一致");
        }
        final List<ClientLocalActions.ActionRecord> actions = actionMapper.findActions(batch.id());
        final Map<String, ClientLocalActions.Result> results = indexedResults(request.results());
        if (actions.size() != results.size()
                || actions.stream().anyMatch(action -> !results.containsKey(action.publicId()))) {
            throw invalid("必须一次提交当前批次的全部本地动作结果");
        }
        final OffsetDateTime completedAt = OffsetDateTime.now(BUSINESS_ZONE);
        boolean succeeded = true;
        for (ClientLocalActions.ActionRecord action : actions) {
            final ClientLocalActions.Result result = results.get(action.publicId());
            succeeded &= result.succeeded();
            if (actionMapper.completeAction(
                    action.id(), batch.id(), result.succeeded() ? "SUCCEEDED" : "FAILED",
                    result.exitCode(), result.stdout(), result.stderr(), result.errorMessage(),
                    completedAt) != 1) {
                throw conflict("本地动作结果已被其他请求处理");
            }
        }
        if (taskMapper.completeStage(
                batch.localStageId(), succeeded ? "SUCCEEDED" : "FAILED",
                null, succeeded ? null : "LOCAL_ACTION_FAILED", completedAt) != 1
                || actionMapper.updateBatchStatus(
                batch.id(), "PENDING", "RESULTS_RECEIVED", null) != 1
                || taskMapper.resumeLocal(task.id(), task.version()) != 1) {
            throw conflict("本地动作完成状态写入失败");
        }
        return new ContinuationContext(
                taskMapper.findByUserAndPublicIdForUpdate(principal.userId(), taskPublicId),
                batch, resultContext(actions, results), succeeded,
                artifactCompletionMessage(actions, succeeded));
    }

    @Transactional
    public void finish(long batchId, boolean succeeded) {
        if (actionMapper.updateBatchStatus(
                batchId, "RESULTS_RECEIVED", succeeded ? "SUCCEEDED" : "FAILED",
                OffsetDateTime.now(BUSINESS_ZONE)) != 1) {
            throw conflict("本地动作批次结束状态写入失败");
        }
    }

    private Map<String, ClientLocalActions.Result> indexedResults(
            List<ClientLocalActions.Result> values) {
        final Map<String, ClientLocalActions.Result> result = new HashMap<>();
        final HashSet<String> ids = new HashSet<>();
        for (ClientLocalActions.Result value : values) {
            if (!ids.add(value.actionId())) {
                throw invalid("本地动作结果不能包含重复编号");
            }
            result.put(value.actionId(), value);
        }
        return result;
    }

    private String resultContext(
            List<ClientLocalActions.ActionRecord> actions,
            Map<String, ClientLocalActions.Result> results) {
        final StringBuilder value = new StringBuilder();
        for (ClientLocalActions.ActionRecord action : actions) {
            final ClientLocalActions.Result result = results.get(action.publicId());
            value.append("动作 ").append(action.sequenceNumber()).append(' ')
                    .append(action.actionType()).append("：")
                    .append(result.succeeded() ? "成功" : "失败").append('\n');
            appendLimited(value, "输出", result.stdout());
            appendLimited(value, "错误", result.stderr());
            appendLimited(value, "说明", result.errorMessage());
            if (value.length() >= MAX_RESULT_CONTEXT) {
                break;
            }
        }
        return value.substring(0, Math.min(value.length(), MAX_RESULT_CONTEXT));
    }

    private String artifactCompletionMessage(
            List<ClientLocalActions.ActionRecord> actions, boolean succeeded) {
        final List<String> names = actions.stream()
                .filter(action -> action.actionType() == ClientLocalActions.Type.CREATE_ARTIFACT
                        || action.actionType() == ClientLocalActions.Type.IMPORT_MEDIA
                        || action.actionType() == ClientLocalActions.Type.PRODUCE_VIDEO)
                .map(ClientLocalActions.ActionRecord::relativePath)
                .filter(value -> value != null && !value.isBlank())
                .toList();
        if (names.isEmpty()) {
            return null;
        }
        final String files = String.join("、", names.stream()
                .map(name -> "“" + name + "”").toList());
        return succeeded
                ? "成果文件" + files + "已保存到当前授权 U 盘。你可以在“成果”中查看和打开。"
                : "成果文件" + files + "保存失败，任务记录和错误信息已保留。请检查提示后重试。";
    }

    private void appendLimited(StringBuilder target, String label, String value) {
        if (value == null || value.isBlank() || target.length() >= MAX_RESULT_CONTEXT) {
            return;
        }
        final int remaining = Math.min(4_000, MAX_RESULT_CONTEXT - target.length());
        target.append(label).append("：")
                .append(value, 0, Math.min(value.length(), remaining)).append('\n');
    }

    private ClientLocalActions.Action response(ClientLocalActions.ActionRecord action) {
        return new ClientLocalActions.Action(
                action.publicId(), action.actionType(), action.relativePath(),
                action.searchPattern(), action.content(),
                planService.arguments(action.argumentsJson()));
    }

    private ClientLocalActions.BatchRecord requiredBatch(long userId, String taskPublicId) {
        final ClientLocalActions.BatchRecord batch = actionMapper.findBatch(userId, taskPublicId);
        if (batch == null) {
            throw new BusinessException(BusinessCode.AI_TASK_NOT_FOUND,
                    "AI 任务没有本地动作批次");
        }
        return batch;
    }

    private BusinessException invalid(String message) {
        return new BusinessException(BusinessCode.COMMON_VALIDATION_FAILED, message);
    }

    private BusinessException conflict(String message) {
        return new BusinessException(BusinessCode.AI_TASK_STATUS_CONFLICT, message);
    }

    public record ContinuationContext(
            ClientAiTaskRecord task, ClientLocalActions.BatchRecord batch,
            String resultContext, boolean localSucceeded,
            String directCompletionMessage) {
    }
}
