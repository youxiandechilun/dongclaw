package com.dongclaw.backend.module.assistant.service.custom;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.web.UserPrincipal;
import com.dongclaw.backend.module.assistant.mapper.AssistantWizardMapper;
import com.dongclaw.backend.module.assistant.model.custom.AssistantWizardSessionRecord;
import com.dongclaw.backend.module.assistant.model.custom.settings.CustomAssistantCreationSettingsRecord;
import com.dongclaw.backend.module.assistant.model.custom.wizard.AssistantWizardRecords;
import com.dongclaw.backend.module.assistant.model.request.custom.AssistantWizardReplyRequest;
import com.dongclaw.backend.module.assistant.model.response.custom.AssistantWizardResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

@Service
public class AssistantWizardService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final AssistantWizardMapper wizardMapper;
    private final CustomAssistantCreationSettingsService settingsService;
    private final AssistantWizardStateService stateService;
    private final AssistantWizardAiService aiService;

    public AssistantWizardService(
            AssistantWizardMapper wizardMapper,
            CustomAssistantCreationSettingsService settingsService,
            AssistantWizardStateService stateService,
            AssistantWizardAiService aiService) {
        this.wizardMapper = wizardMapper;
        this.settingsService = settingsService;
        this.stateService = stateService;
        this.aiService = aiService;
    }

    public AssistantWizardResponse start(UserPrincipal principal) {
        final CustomAssistantCreationSettingsRecord settings =
                settingsService.requiredSettings();
        return response(stateService.start(principal, settings));
    }

    @Transactional(readOnly = true)
    public AssistantWizardResponse get(UserPrincipal principal, String wizardSessionId) {
        return response(required(principal.userId(), wizardSessionId));
    }

    public AssistantWizardResponse reply(
            UserPrincipal principal,
            String wizardSessionId,
            AssistantWizardReplyRequest request) {
        if (!wizardSessionId.equals(request.wizardSessionId())) {
            throw new BusinessException(BusinessCode.COMMON_VALIDATION_FAILED,
                    "路径向导编号与请求体不一致");
        }
        final AssistantWizardRecords.ReplyClaim claim =
                stateService.claimReply(principal, wizardSessionId);
        final AssistantWizardAiService.GenerationOutcome outcome =
                aiService.generate(claim, request.content());
        if (outcome.response() == null) {
            stateService.failReply(claim, outcome.attempts());
            throw new BusinessException(BusinessCode.AI_SERVICE_UNAVAILABLE,
                    safeFailureMessage(outcome.failureMessage()));
        }
        final AssistantWizardSessionRecord session = stateService.finishReply(
                principal, claim, request.content(), outcome.response(), outcome.attempts());
        return response(session);
    }

    private AssistantWizardResponse response(AssistantWizardSessionRecord session) {
        if ("EXPIRED".equals(session.status())
                || "CANCELLED".equals(session.status())
                || session.expiresAt().isBefore(OffsetDateTime.now(BUSINESS_ZONE))) {
            throw new BusinessException(BusinessCode.ASSISTANT_WIZARD_STATUS_CONFLICT,
                    "创建向导已经过期或取消");
        }
        final List<AssistantWizardRecords.SuggestedReply> replies =
                wizardMapper.listSuggestedReplies(session.id());
        final List<AssistantWizardResponse.Turn> turns = wizardMapper.listTurns(session.id())
                .stream().map(turn -> new AssistantWizardResponse.Turn(
                        turn.publicId(), turn.role(), turn.content(), turn.createdAt(),
                        repliesFor(turn.id(), replies))).toList();
        final List<AssistantWizardResponse.ConfirmedField> fields =
                wizardMapper.listConfirmedFields(session.id()).stream()
                        .map(field -> new AssistantWizardResponse.ConfirmedField(
                                field.key(), field.label(), field.value()))
                        .toList();
        return new AssistantWizardResponse(
                session.publicId(), session.step(), turns, fields,
                session.draftName(), session.draftRoleInstruction(),
                Long.toString(session.estimatedPoints()));
    }

    private List<String> repliesFor(
            long turnId, List<AssistantWizardRecords.SuggestedReply> replies) {
        final List<String> result = new ArrayList<>();
        for (AssistantWizardRecords.SuggestedReply reply : replies) {
            if (reply.turnId() == turnId) {
                result.add(reply.replyText());
            }
        }
        return List.copyOf(result);
    }

    private AssistantWizardSessionRecord required(long userId, String publicId) {
        final AssistantWizardSessionRecord session = wizardMapper.findOwned(userId, publicId);
        if (session == null) {
            throw new BusinessException(BusinessCode.ASSISTANT_WIZARD_NOT_FOUND,
                    "创建向导会话不存在");
        }
        return session;
    }

    private String safeFailureMessage(String message) {
        if (message == null || message.isBlank()) {
            return "创建向导 AI 调用失败";
        }
        return message.length() <= 255 ? message : message.substring(0, 255);
    }
}
