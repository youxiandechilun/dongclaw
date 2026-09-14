package com.dongclaw.backend.module.conversation.service;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.security.TokenGenerator;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.UserPrincipal;
import com.dongclaw.backend.module.conversation.mapper.ChatMessageMapper;
import com.dongclaw.backend.module.conversation.mapper.ChatSessionMapper;
import com.dongclaw.backend.module.conversation.model.message.ChatMessageCreation;
import com.dongclaw.backend.module.conversation.model.message.ChatMessageOrigin;
import com.dongclaw.backend.module.conversation.model.message.ChatMessagePageCriteria;
import com.dongclaw.backend.module.conversation.model.message.ChatMessageRecord;
import com.dongclaw.backend.module.conversation.model.message.ChatMessageRole;
import com.dongclaw.backend.module.conversation.model.request.message.MessagePageQuery;
import com.dongclaw.backend.module.conversation.model.request.message.MessageContentAcknowledgementRequest;
import com.dongclaw.backend.module.conversation.model.request.message.SendMessageRequest;
import com.dongclaw.backend.module.conversation.model.response.message.ChatMessageResponse;
import com.dongclaw.backend.module.conversation.model.response.message.MessageContentAcknowledgementResponse;
import com.dongclaw.backend.module.conversation.model.response.message.MessagePageResponse;
import com.dongclaw.backend.module.conversation.model.response.message.SendMessageResultResponse;
import com.dongclaw.backend.module.conversation.model.session.ChatSessionRecord;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.HashSet;

@Service
public class ClientMessageService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");
    private static final int FIRST_MESSAGE_TITLE_LENGTH = 40;

    private final ChatMessageMapper messageMapper;
    private final ChatSessionMapper sessionMapper;
    private final PublicIdGenerator publicIdGenerator;
    private final TokenGenerator tokenGenerator;

    public ClientMessageService(
            ChatMessageMapper messageMapper,
            ChatSessionMapper sessionMapper,
            PublicIdGenerator publicIdGenerator,
            TokenGenerator tokenGenerator) {
        this.messageMapper = messageMapper;
        this.sessionMapper = sessionMapper;
        this.publicIdGenerator = publicIdGenerator;
        this.tokenGenerator = tokenGenerator;
    }

    public MessagePageResponse page(
            UserPrincipal principal,
            String sessionPublicId,
            MessagePageQuery query) {
        requiredSession(principal.userId(), sessionPublicId, false);
        if (query.beforeMessageId() != null
                && messageMapper.findByUserSessionAndPublicId(
                        principal.userId(), sessionPublicId,
                        query.beforeMessageId()) == null) {
            throw new BusinessException(BusinessCode.CHAT_MESSAGE_NOT_FOUND,
                    "消息游标不存在或不属于当前会话");
        }
        final List<ChatMessageRecord> records = new ArrayList<>(messageMapper.page(
                new ChatMessagePageCriteria(
                        principal.userId(), sessionPublicId,
                        query.beforeMessageId(), query.pageSize() + 1)));
        final boolean hasMore = records.size() > query.pageSize();
        if (hasMore) {
            records.remove(records.size() - 1);
        }
        Collections.reverse(records);
        final String nextCursor = hasMore && !records.isEmpty()
                ? records.getFirst().publicId()
                : null;
        return new MessagePageResponse(
                records.stream().map(this::response).toList(), hasMore, nextCursor);
    }

    @Transactional
    public SendMessageResultResponse send(
            UserPrincipal principal,
            String sessionPublicId,
            SendMessageRequest request,
            String idempotencyKey) {
        validateIdempotencyKey(idempotencyKey);
        final ChatSessionRecord session = requiredSession(
                principal.userId(), sessionPublicId, true);
        final String keyHash = tokenGenerator.hash(idempotencyKey);
        final String fingerprint = tokenGenerator.hash(fingerprintSource(
                sessionPublicId, request.content(), request.materialIds()));
        final ChatMessageRecord existing = messageMapper.findBySessionAndIdempotencyHash(
                principal.userId(), sessionPublicId, keyHash);
        if (existing != null) {
            return replay(existing, fingerprint);
        }
        final String publicId = publicIdGenerator.generate();
        final OffsetDateTime createdAt = OffsetDateTime.now(BUSINESS_ZONE);
        final int inserted = messageMapper.insert(new ChatMessageCreation(
                publicId, session.id(), ChatMessageRole.USER, ChatMessageOrigin.CLIENT,
                null, request.content(), tokenGenerator.hash(request.content()),
                createdAt.plusHours(24), null, keyHash, fingerprint));
        if (inserted != 1) {
            final ChatMessageRecord concurrent = messageMapper.findBySessionAndIdempotencyHash(
                    principal.userId(), sessionPublicId, keyHash);
            if (concurrent == null) {
                throw new IllegalStateException("消息写入异常");
            }
            return replay(concurrent, fingerprint);
        }
        renameUntitledSession(session, publicId, request.content());
        if (sessionMapper.touch(session.id(), principal.userId(),
                OffsetDateTime.now(BUSINESS_ZONE)) != 1) {
            throw new IllegalStateException("会话活跃时间更新异常");
        }
        final ChatMessageRecord created = requiredMessage(
                principal.userId(), sessionPublicId, publicId);
        return new SendMessageResultResponse(response(created), null, null);
    }

    /** 首条消息只替换系统默认标题；用户手工重命名过的会话保持不变。 */
    private void renameUntitledSession(
            ChatSessionRecord session,
            String firstMessagePublicId,
            String content) {
        final String defaultTitle = session.assistantName() + " 会话";
        if (!defaultTitle.equals(session.title())) {
            return;
        }
        final String normalized = content.strip().replaceAll("\\s+", " ");
        final int codePointCount = normalized.codePointCount(0, normalized.length());
        final int end = codePointCount <= FIRST_MESSAGE_TITLE_LENGTH
                ? normalized.length()
                : normalized.offsetByCodePoints(0, FIRST_MESSAGE_TITLE_LENGTH);
        final String title = normalized.substring(0, end);
        sessionMapper.renameFirstMessageTitle(
                session.id(), session.userId(), defaultTitle,
                firstMessagePublicId, title);
    }

    @Transactional
    public MessageContentAcknowledgementResponse acknowledgeContents(
            UserPrincipal principal,
            String sessionPublicId,
            MessageContentAcknowledgementRequest request) {
        requiredSession(principal.userId(), sessionPublicId, true);
        final HashSet<String> messageIds = new HashSet<>();
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        int acknowledged = 0;
        for (MessageContentAcknowledgementRequest.Item item : request.messages()) {
            if (!messageIds.add(item.messageId())) {
                throw new BusinessException(BusinessCode.COMMON_VALIDATION_FAILED,
                        "消息确认列表不能包含重复编号");
            }
            final ChatMessageRecord message = requiredMessage(
                    principal.userId(), sessionPublicId, item.messageId());
            if (!message.contentSha256().equals(item.contentSha256())) {
                throw new BusinessException(BusinessCode.COMMON_VALIDATION_FAILED,
                        "消息正文摘要与云端中转记录不一致");
            }
            if (message.content() == null) {
                acknowledged++;
                continue;
            }
            if (messageMapper.acknowledgeContent(
                    principal.userId(), sessionPublicId, item.messageId(),
                    item.contentSha256(), now) != 1) {
                throw new BusinessException(
                        BusinessCode.CHAT_MESSAGE_CONTENT_UNAVAILABLE,
                        "消息仍被运行中的任务使用，暂时不能清除云端正文");
            }
            acknowledged++;
        }
        return new MessageContentAcknowledgementResponse(acknowledged);
    }

    public ChatMessageRecord requiredOwned(
            UserPrincipal principal,
            String sessionPublicId,
            String messagePublicId) {
        return requiredMessage(principal.userId(), sessionPublicId, messagePublicId);
    }

    private SendMessageResultResponse replay(
            ChatMessageRecord existing,
            String fingerprint) {
        if (!fingerprint.equals(existing.requestFingerprint())) {
            throw new BusinessException(BusinessCode.COMMON_IDEMPOTENCY_CONFLICT,
                    "相同 Idempotency-Key 已用于不同的消息请求");
        }
        return new SendMessageResultResponse(response(existing), null, null);
    }

    private ChatSessionRecord requiredSession(
            long userId,
            String sessionPublicId,
            boolean forUpdate) {
        final ChatSessionRecord session = forUpdate
                ? sessionMapper.findByUserAndPublicIdForUpdate(userId, sessionPublicId)
                : sessionMapper.findByUserAndPublicId(userId, sessionPublicId);
        if (session == null) {
            throw new BusinessException(BusinessCode.SESSION_NOT_FOUND, "会话不存在");
        }
        return session;
    }

    private ChatMessageRecord requiredMessage(
            long userId,
            String sessionPublicId,
            String messagePublicId) {
        final ChatMessageRecord message = messageMapper.findByUserSessionAndPublicId(
                userId, sessionPublicId, messagePublicId);
        if (message == null) {
            throw new BusinessException(BusinessCode.CHAT_MESSAGE_NOT_FOUND, "消息不存在");
        }
        return message;
    }

    private ChatMessageResponse response(ChatMessageRecord record) {
        return new ChatMessageResponse(
                record.publicId(), record.sessionPublicId(), record.role(), record.origin(),
                record.originChannelLabel(), record.content(), record.contentSha256(),
                record.contentExpiresAt(), record.content() != null, List.of(),
                record.taskPublicId(), null, record.createdAt());
    }

    private void validateIdempotencyKey(String value) {
        if (value == null || value.isBlank() || value.length() > 128) {
            throw new BusinessException(BusinessCode.COMMON_VALIDATION_FAILED,
                    "Idempotency-Key 长度必须在 1 到 128 之间");
        }
    }

    private String fingerprintSource(
            String sessionPublicId,
            String content,
            List<String> materialIds) {
        final StringBuilder source = new StringBuilder()
                .append(sessionPublicId.length()).append(':').append(sessionPublicId)
                .append('|').append(content.length()).append(':').append(content)
                .append('|').append(materialIds.size());
        for (String materialId : materialIds) {
            source.append('|').append(materialId.length()).append(':').append(materialId);
        }
        return source.toString();
    }
}
