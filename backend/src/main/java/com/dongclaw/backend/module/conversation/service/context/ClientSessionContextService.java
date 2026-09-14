package com.dongclaw.backend.module.conversation.service.context;

import com.dongclaw.backend.module.conversation.mapper.ChatContextMapper;
import com.dongclaw.backend.module.conversation.model.context.ChatContextMessageRecord;
import com.dongclaw.backend.module.conversation.model.context.ChatSessionContextRecord;
import com.dongclaw.backend.module.conversation.model.message.ChatMessageRole;
import com.dongclaw.backend.module.conversation.model.response.session.SessionContextResponse;
import com.dongclaw.backend.module.conversation.model.session.ChatSessionRecord;
import com.dongclaw.backend.module.conversation.service.ClientSessionService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

@Service
public class ClientSessionContextService {

    public static final long CONTEXT_LIMIT_UNITS = 200_000;
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");
    private static final int MANUAL_RETAINED_MESSAGES = 4;
    private static final int AUTO_RETAINED_MESSAGES = 2;
    private static final int MAX_SUMMARY_CHARS = 40_000;
    private static final int MAX_MESSAGE_SUMMARY_CHARS = 1_600;

    private final ClientSessionService sessionService;
    private final ChatContextMapper contextMapper;
    private final ConversationUnitEstimator estimator;

    public ClientSessionContextService(
            ClientSessionService sessionService,
            ChatContextMapper contextMapper,
            ConversationUnitEstimator estimator) {
        this.sessionService = sessionService;
        this.contextMapper = contextMapper;
        this.estimator = estimator;
    }

    @Transactional(readOnly = true)
    public SessionContextResponse status(long userId, String sessionPublicId) {
        sessionService.requiredOwned(userId, sessionPublicId);
        return currentStatus(userId, sessionPublicId);
    }

    @Transactional
    public SessionContextResponse compact(long userId, String sessionPublicId) {
        final ChatSessionRecord session = sessionService.requiredOwned(userId, sessionPublicId);
        compactInternal(session, MANUAL_RETAINED_MESSAGES);
        return currentStatus(userId, sessionPublicId);
    }

    /** 在任务发往模型前组装真实会话上下文；达到 200K 时自动压缩历史。 */
    @Transactional
    public String prompt(long userId, String sessionPublicId) {
        final ChatSessionRecord session = sessionService.requiredOwned(userId, sessionPublicId);
        if (currentStatus(userId, sessionPublicId).usedUnits() >= CONTEXT_LIMIT_UNITS) {
            compactInternal(session, AUTO_RETAINED_MESSAGES);
        }
        final ChatSessionContextRecord snapshot = contextMapper.find(userId, sessionPublicId);
        final List<ChatContextMessageRecord> messages = contextMapper.messagesAfter(
                userId, sessionPublicId,
                snapshot == null ? null : snapshot.throughMessageId());
        final StringBuilder prompt = new StringBuilder();
        if (snapshot != null && !snapshot.summary().isBlank()) {
            prompt.append("以下是本会话较早内容的压缩摘要：\n")
                    .append(snapshot.summary()).append("\n\n");
        }
        prompt.append("以下是本会话最近消息，请结合上下文回答最后一条用户消息：\n");
        for (ChatContextMessageRecord message : messages) {
            appendMessage(prompt, message, false);
        }
        return prompt.toString();
    }

    private SessionContextResponse currentStatus(long userId, String sessionPublicId) {
        final ChatSessionContextRecord snapshot = contextMapper.find(userId, sessionPublicId);
        final List<ChatContextMessageRecord> messages = contextMapper.messagesAfter(
                userId, sessionPublicId,
                snapshot == null ? null : snapshot.throughMessageId());
        long used = snapshot == null ? 0 : estimator.estimate(snapshot.summary());
        for (ChatContextMessageRecord message : messages) {
            used = Math.addExact(used, estimator.estimate(message.content()) + 4);
        }
        final long bounded = Math.min(used, CONTEXT_LIMIT_UNITS);
        final int percent = (int) Math.min(100,
                (bounded * 100 + CONTEXT_LIMIT_UNITS - 1) / CONTEXT_LIMIT_UNITS);
        return new SessionContextResponse(
                used, CONTEXT_LIMIT_UNITS, Math.max(0, CONTEXT_LIMIT_UNITS - used),
                percent, messages.size() > 1,
                snapshot == null ? null : snapshot.compactedAt());
    }

    private void compactInternal(ChatSessionRecord session, int retainedMessages) {
        final ChatSessionContextRecord previous = contextMapper.find(
                session.userId(), session.publicId());
        final List<ChatContextMessageRecord> pending = contextMapper.messagesAfter(
                session.userId(), session.publicId(),
                previous == null ? null : previous.throughMessageId());
        final int compactCount = Math.max(0, pending.size() - retainedMessages);
        if (compactCount == 0) {
            return;
        }
        final StringBuilder summary = new StringBuilder(
                previous == null ? "" : previous.summary());
        if (!summary.isEmpty()) {
            summary.append('\n');
        }
        for (int index = 0; index < compactCount; index++) {
            appendMessage(summary, pending.get(index), true);
        }
        final String boundedSummary = boundSummary(summary.toString());
        final ChatContextMessageRecord boundary = pending.get(compactCount - 1);
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        final long estimatedUnits = estimator.estimate(boundedSummary);
        final int changed = previous == null
                ? contextMapper.insert(session.id(), boundedSummary, boundary.id(),
                        estimatedUnits, now)
                : contextMapper.update(session.id(), boundedSummary, boundary.id(),
                        estimatedUnits, now, previous.version());
        if (changed != 1) {
            throw new IllegalStateException("会话上下文压缩状态已变化，请重试");
        }
    }

    private void appendMessage(
            StringBuilder target,
            ChatContextMessageRecord message,
            boolean summarize) {
        target.append(message.role() == ChatMessageRole.USER ? "用户：" : "助手：");
        final String content = message.content() == null ? "" : message.content().strip();
        target.append(summarize ? truncate(content, MAX_MESSAGE_SUMMARY_CHARS) : content)
                .append('\n');
    }

    private String truncate(String value, int maximumChars) {
        if (value.length() <= maximumChars) {
            return value;
        }
        return value.substring(0, maximumChars) + "…";
    }

    private String boundSummary(String value) {
        if (value.length() <= MAX_SUMMARY_CHARS) {
            return value;
        }
        final int tailLength = MAX_SUMMARY_CHARS - 5_000;
        return value.substring(0, 5_000)
                + "\n……较早的重复细节已折叠……\n"
                + value.substring(value.length() - tailLength);
    }
}
