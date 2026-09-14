package com.dongclaw.backend.module.assistant.service.custom;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.common.web.UserPrincipal;
import com.dongclaw.backend.module.assistant.mapper.AssistantWizardMapper;
import com.dongclaw.backend.module.assistant.mapper.CustomAssistantMapper;
import com.dongclaw.backend.module.assistant.model.custom.AssistantWizardCommands;
import com.dongclaw.backend.module.assistant.model.custom.AssistantWizardSessionRecord;
import com.dongclaw.backend.module.assistant.model.custom.settings.CustomAssistantCreationSettingsRecord;
import com.dongclaw.backend.module.assistant.model.custom.wizard.AssistantWizardAiResponse;
import com.dongclaw.backend.module.assistant.model.custom.wizard.AssistantWizardRecords;
import com.dongclaw.backend.module.point.mapper.PointAccountMapper;
import com.dongclaw.backend.module.point.mapper.PointTransactionMapper;
import com.dongclaw.backend.module.point.model.enums.PointTransactionSource;
import com.dongclaw.backend.module.point.model.enums.PointTransactionType;
import com.dongclaw.backend.module.point.model.record.PointAccountRecord;
import com.dongclaw.backend.module.point.model.record.PointTransactionCreation;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

@Service
public class AssistantWizardStateService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");
    private static final String FIRST_QUESTION =
            "你希望这只 dong虾 主要在什么工作场景中帮助你？请先描述最常见的一种场景。";
    private static final List<String> FIRST_SUGGESTIONS = List.of(
            "整理会议纪要并跟进待办",
            "分析业务数据并输出周报",
            "撰写和检查技术方案");

    private final AssistantWizardMapper wizardMapper;
    private final CustomAssistantMapper customAssistantMapper;
    private final PointAccountMapper accountMapper;
    private final PointTransactionMapper transactionMapper;
    private final PublicIdGenerator publicIdGenerator;

    public AssistantWizardStateService(
            AssistantWizardMapper wizardMapper,
            CustomAssistantMapper customAssistantMapper,
            PointAccountMapper accountMapper,
            PointTransactionMapper transactionMapper,
            PublicIdGenerator publicIdGenerator) {
        this.wizardMapper = wizardMapper;
        this.customAssistantMapper = customAssistantMapper;
        this.accountMapper = accountMapper;
        this.transactionMapper = transactionMapper;
        this.publicIdGenerator = publicIdGenerator;
    }

    @Transactional
    public AssistantWizardSessionRecord start(
            UserPrincipal principal,
            CustomAssistantCreationSettingsRecord settings) {
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        if (customAssistantMapper.lockUser(principal.userId()) == null) {
            throw new BusinessException(BusinessCode.USER_NOT_FOUND, "用户不存在");
        }
        final PointAccountRecord account = accountMapper.findByUserIdForUpdate(
                principal.userId());
        if (account == null) {
            throw new BusinessException(BusinessCode.POINTS_INSUFFICIENT,
                    "积分账户不存在");
        }
        final AssistantWizardSessionRecord open = wizardMapper.findLatestOpenForUpdate(
                principal.userId(), now);
        if (open != null) {
            return open;
        }
        final String sessionPublicId = publicIdGenerator.generate();
        reservePoints(account, sessionPublicId, settings.estimatedPoints());
        final AssistantWizardCommands.CreateSession creation =
                new AssistantWizardCommands.CreateSession(
                        sessionPublicId, principal.userId(), settings.estimatedPoints(),
                        settings.version(), settings.sceneRouteId(), settings.billingRuleId(),
                        settings.maximumTurns(), settings.maximumOutputUnits(),
                        settings.requestTimeoutSeconds(), settings.runtimeSceneCode(),
                        settings.runtimeBillingRuleKey(), now.plusHours(24));
        if (wizardMapper.insert(creation) != 1) {
            throw new IllegalStateException("创建向导会话写入异常");
        }
        final AssistantWizardSessionRecord session = requiredForUpdate(
                principal.userId(), sessionPublicId);
        insertTurn(session.id(), "WIZARD", FIRST_QUESTION, FIRST_SUGGESTIONS);
        return session;
    }

    @Transactional
    public AssistantWizardRecords.ReplyClaim claimReply(
            UserPrincipal principal,
            String wizardSessionId) {
        final AssistantWizardSessionRecord session = requiredForUpdate(
                principal.userId(), wizardSessionId);
        requireReplyable(session);
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        if (wizardMapper.claimReply(
                session.id(), session.version(), session.maximumTurns(), now) != 1) {
            throw statusConflict("创建向导状态已经变化，请刷新后重试");
        }
        return new AssistantWizardRecords.ReplyClaim(
                session.id(), session.publicId(), session.version() + 1,
                session.sceneRouteId(), session.maximumTurns(),
                session.maximumOutputUnits(), session.requestTimeoutSeconds(),
                session.userTurnCount(), wizardMapper.listTurns(session.id()));
    }

    @Transactional
    public AssistantWizardSessionRecord finishReply(
            UserPrincipal principal,
            AssistantWizardRecords.ReplyClaim claim,
            String userContent,
            AssistantWizardAiResponse aiResponse,
            List<AssistantWizardRecords.AiAttempt> attempts) {
        recordAttempts(claim.sessionId(), attempts);
        insertTurn(claim.sessionId(), "USER", userContent.strip(), List.of());
        insertTurn(claim.sessionId(), "WIZARD", aiResponse.message().strip(),
                aiResponse.suggestedReplies());
        upsertConfirmedFields(claim.sessionId(), aiResponse.confirmedFields());
        final AssistantWizardAiResponse.RoleDraft draft = aiResponse.roleDraft();
        if (draft != null) {
            replaceRoleDraft(claim.sessionId(), draft);
        }
        final AssistantWizardCommands.FinishReply finish =
                new AssistantWizardCommands.FinishReply(
                        claim.sessionId(), claim.claimedVersion(), aiResponse.nextStep(),
                        draft == null ? null : draft.roleInstruction().strip(),
                        draft == null ? null : draft.greeting().strip(),
                        draft == null ? null : draft.rolePositioning().strip(),
                        draft == null ? null : draft.toneAndStyle().strip(),
                        draft == null ? null : draft.defaultDeliveryFormat().strip(),
                        draft == null ? null : draft.workflowPreference().strip());
        if (wizardMapper.finishReply(finish) != 1) {
            throw statusConflict("创建向导回复结果写入冲突");
        }
        return requiredForUpdate(principal.userId(), claim.sessionPublicId());
    }

    @Transactional
    public void failReply(
            AssistantWizardRecords.ReplyClaim claim,
            List<AssistantWizardRecords.AiAttempt> attempts) {
        recordAttempts(claim.sessionId(), attempts);
        if (wizardMapper.releaseReply(claim.sessionId(), claim.claimedVersion()) != 1) {
            throw statusConflict("创建向导失败状态恢复冲突");
        }
    }

    @Scheduled(fixedDelay = 60_000L)
    @Transactional
    public void expireAbandonedSessions() {
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        for (AssistantWizardSessionRecord session :
                wizardMapper.listExpiredForUpdate(now, 100)) {
            final PointAccountRecord account = accountMapper.findByUserIdForUpdate(
                    session.userId());
            if (account == null || accountMapper.releaseTaskPoints(
                    account.id(), account.version(), session.estimatedPoints()) != 1) {
                throw new IllegalStateException("过期创建向导积分释放异常");
            }
            if (transactionMapper.insert(new PointTransactionCreation(
                    publicIdGenerator.generate(), account.id(),
                    PointTransactionType.TASK_REFUND, session.estimatedPoints(),
                    account.availablePoints() + session.estimatedPoints(),
                    "ASSISTANT_WIZARD_EXPIRATION:" + session.publicId(),
                    "过期自定义 dong虾创建向导释放预留积分",
                    PointTransactionSource.TASK, null, null, null,
                    RequestContext.requestId())) != 1
                    || wizardMapper.markExpired(session.id(), session.version()) != 1) {
                throw new IllegalStateException("过期创建向导状态写入异常");
            }
        }
    }

    private void reservePoints(
            PointAccountRecord account, String sessionPublicId, long points) {
        if (account.availablePoints() < points
                || accountMapper.reserveTaskPoints(
                account.id(), account.version(), points) != 1) {
            throw new BusinessException(BusinessCode.POINTS_INSUFFICIENT, "可用积分不足");
        }
        if (transactionMapper.insert(new PointTransactionCreation(
                publicIdGenerator.generate(), account.id(),
                PointTransactionType.TASK_RESERVATION, -points,
                account.availablePoints() - points,
                "ASSISTANT_WIZARD_RESERVATION:" + sessionPublicId,
                "自定义 dong虾创建向导积分预留", PointTransactionSource.TASK,
                null, null, null, RequestContext.requestId())) != 1) {
            throw new IllegalStateException("创建向导积分预留流水写入异常");
        }
    }

    private void requireReplyable(AssistantWizardSessionRecord session) {
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        final boolean snapshotsPresent = session.sceneRouteId() != null
                && session.billingRuleId() != null && session.maximumTurns() != null
                && session.maximumOutputUnits() != null
                && session.requestTimeoutSeconds() != null;
        if (!"ACTIVE".equals(session.status())
                || !("SCENARIO".equals(session.step()) || "ROLE".equals(session.step()))
                || !session.expiresAt().isAfter(now)
                || session.userTurnCount() >= value(session.maximumTurns())
                || !snapshotsPresent) {
            throw statusConflict("当前创建向导不能继续回答");
        }
    }

    private int value(Integer value) {
        return value == null ? 0 : value;
    }

    private void insertTurn(
            long sessionId, String role, String content, List<String> suggestions) {
        final String turnPublicId = publicIdGenerator.generate();
        if (wizardMapper.insertTurn(new AssistantWizardCommands.CreateTurn(
                turnPublicId, sessionId, role, content)) != 1) {
            throw new IllegalStateException("创建向导轮次写入异常");
        }
        final Long turnId = wizardMapper.findTurnId(turnPublicId);
        if (turnId == null) {
            throw new IllegalStateException("创建向导轮次写入结果不可读");
        }
        for (int index = 0; index < suggestions.size(); index++) {
            if (wizardMapper.insertSuggestedReply(
                    turnId, index, suggestions.get(index).strip()) != 1) {
                throw new IllegalStateException("创建向导建议回答写入异常");
            }
        }
    }

    private void upsertConfirmedFields(
            long sessionId,
            List<AssistantWizardAiResponse.ConfirmedField> fields) {
        for (int index = 0; index < fields.size(); index++) {
            final AssistantWizardAiResponse.ConfirmedField field = fields.get(index);
            if (wizardMapper.upsertConfirmedField(
                    new AssistantWizardCommands.ConfirmedField(
                            sessionId, field.key(), field.label().strip(),
                            field.value().strip(), index)) < 1) {
                throw new IllegalStateException("创建向导确认字段写入异常");
            }
        }
    }

    private void replaceRoleDraft(
            long sessionId, AssistantWizardAiResponse.RoleDraft draft) {
        wizardMapper.deleteRoleItems(sessionId);
        insertItems(sessionId, "CAPABLE_TASK", draft.capableTasks());
        insertItems(sessionId, "EXCLUDED_TASK", draft.excludedTasks());
        insertItems(sessionId, "QUESTION", draft.questionsToAsk());
        wizardMapper.deleteRoleExamples(sessionId);
        for (int index = 0; index < draft.examples().size(); index++) {
            final AssistantWizardAiResponse.Example example = draft.examples().get(index);
            if (wizardMapper.insertRoleExample(new AssistantWizardCommands.RoleExample(
                    sessionId, example.userMessage().strip(),
                    example.assistantReply().strip(), index)) != 1) {
                throw new IllegalStateException("创建向导角色示例写入异常");
            }
        }
    }

    private void insertItems(long sessionId, String type, List<String> items) {
        for (int index = 0; index < items.size(); index++) {
            if (wizardMapper.insertRoleItem(new AssistantWizardCommands.RoleItem(
                    sessionId, type, index, items.get(index).strip())) != 1) {
                throw new IllegalStateException("创建向导角色条目写入异常");
            }
        }
    }

    private void recordAttempts(
            long sessionId, List<AssistantWizardRecords.AiAttempt> attempts) {
        for (AssistantWizardRecords.AiAttempt attempt : attempts) {
            if (wizardMapper.insertAiCall(new AssistantWizardCommands.AiCall(
                    publicIdGenerator.generate(), sessionId, attempt.attemptNumber(),
                    attempt.connectionVersionId(), attempt.modelId(),
                    attempt.providerRequestId(), attempt.inputUnits(),
                    attempt.outputUnits(), attempt.latencyMs(), attempt.succeeded(),
                    attempt.resultCode(), attempt.occurredAt())) != 1) {
                throw new IllegalStateException("创建向导 AI 调用记录写入异常");
            }
        }
    }

    private AssistantWizardSessionRecord requiredForUpdate(long userId, String publicId) {
        final AssistantWizardSessionRecord session =
                wizardMapper.findOwnedForUpdate(userId, publicId);
        if (session == null) {
            throw new BusinessException(BusinessCode.ASSISTANT_WIZARD_NOT_FOUND,
                    "创建向导会话不存在");
        }
        return session;
    }

    private BusinessException statusConflict(String message) {
        return new BusinessException(BusinessCode.ASSISTANT_WIZARD_STATUS_CONFLICT, message);
    }
}
