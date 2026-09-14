package com.dongclaw.backend.module.conversation.service;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.UserPrincipal;
import com.dongclaw.backend.module.assistant.model.runtime.AssistantExecutionProfile;
import com.dongclaw.backend.module.assistant.service.runtime.AssistantExecutionProfileService;
import com.dongclaw.backend.module.conversation.mapper.ChatSessionMapper;
import com.dongclaw.backend.module.conversation.model.request.session.CreateSessionRequest;
import com.dongclaw.backend.module.conversation.model.request.session.SessionListQuery;
import com.dongclaw.backend.module.conversation.model.request.session.SessionSearchQuery;
import com.dongclaw.backend.module.conversation.model.response.session.AssistantSessionGroupResponse;
import com.dongclaw.backend.module.conversation.model.response.session.ChatSessionSummaryResponse;
import com.dongclaw.backend.module.conversation.model.response.session.SessionListItemResponse;
import com.dongclaw.backend.module.conversation.model.response.session.SessionOpeningResponse;
import com.dongclaw.backend.module.conversation.model.response.session.SessionSearchResponse;
import com.dongclaw.backend.module.conversation.model.session.AssistantType;
import com.dongclaw.backend.module.conversation.model.session.ChatSessionCreation;
import com.dongclaw.backend.module.conversation.model.session.ChatSessionListCriteria;
import com.dongclaw.backend.module.conversation.model.session.ChatSessionRecord;
import com.dongclaw.backend.module.conversation.model.session.ChatSessionSearchCriteria;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

@Service
public class ClientSessionService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");
    private static final int DEFAULT_RECENT_LIMIT = 10;
    private static final int ASSISTANT_SESSION_LIMIT = 100;
    private static final int GROUPED_SESSION_LIMIT = 500;
    private static final int SEARCH_ASSISTANT_LIMIT = 20;
    private static final int SEARCH_SESSION_LIMIT = 50;

    private final ChatSessionMapper sessionMapper;
    private final AssistantExecutionProfileService assistantProfileService;
    private final PublicIdGenerator publicIdGenerator;

    public ClientSessionService(
            ChatSessionMapper sessionMapper,
            AssistantExecutionProfileService assistantProfileService,
            PublicIdGenerator publicIdGenerator) {
        this.sessionMapper = sessionMapper;
        this.assistantProfileService = assistantProfileService;
        this.publicIdGenerator = publicIdGenerator;
    }

    public List<SessionListItemResponse> list(UserPrincipal principal, SessionListQuery query) {
        validateListQuery(query);
        if (Boolean.TRUE.equals(query.grouped())) {
            return grouped(sessionMapper.list(new ChatSessionListCriteria(
                    principal.userId(), null, false, GROUPED_SESSION_LIMIT)));
        }
        final boolean recent = query.scope() != null;
        final int limit = recent
                ? query.limit() == null ? DEFAULT_RECENT_LIMIT : query.limit()
                : ASSISTANT_SESSION_LIMIT;
        return sessionMapper.list(new ChatSessionListCriteria(
                        principal.userId(), query.assistantId(), recent, limit))
                .stream()
                .map(this::summary)
                .map(SessionListItemResponse.class::cast)
                .toList();
    }

    @Transactional
    public ChatSessionSummaryResponse create(
            UserPrincipal principal,
            CreateSessionRequest request) {
        final AssistantExecutionProfile assistant = assistantProfileService.required(
                principal.userId(), request.assistantId());
        final String publicId = publicIdGenerator.generate();
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        final String title = assistant.assistantName() + " 会话";
        if (sessionMapper.insert(new ChatSessionCreation(
                publicId, principal.userId(),
                AssistantType.valueOf(assistant.assistantKind().name()),
                assistant.officialAssistantId(), assistant.customAssistantId(),
                title, now)) != 1) {
            throw new IllegalStateException("会话写入异常");
        }
        return summary(required(principal.userId(), publicId));
    }

    public ChatSessionSummaryResponse detail(UserPrincipal principal, String sessionPublicId) {
        return summary(required(principal.userId(), sessionPublicId));
    }

    @Transactional
    public ChatSessionSummaryResponse rename(
            UserPrincipal principal,
            String sessionPublicId,
            String title) {
        required(principal.userId(), sessionPublicId);
        if (sessionMapper.rename(principal.userId(), sessionPublicId, title) != 1) {
            throw statusConflict("会话标题更新失败，请重新获取会话状态");
        }
        return summary(required(principal.userId(), sessionPublicId));
    }

    @Transactional
    public ChatSessionSummaryResponse pin(
            UserPrincipal principal,
            String sessionPublicId,
            boolean pinned) {
        required(principal.userId(), sessionPublicId);
        if (sessionMapper.updatePinned(principal.userId(), sessionPublicId, pinned) != 1) {
            throw statusConflict("会话置顶状态更新失败，请重新获取会话状态");
        }
        return summary(required(principal.userId(), sessionPublicId));
    }

    @Transactional
    public void delete(UserPrincipal principal, String sessionPublicId) {
        final ChatSessionRecord session = required(principal.userId(), sessionPublicId);
        if (session.unfinishedTaskCount() > 0) {
            throw statusConflict("会话仍有未完成任务，暂时不能删除");
        }
        if (sessionMapper.softDelete(principal.userId(), sessionPublicId,
                OffsetDateTime.now(BUSINESS_ZONE)) != 1) {
            throw statusConflict("会话删除失败，请重新获取会话状态");
        }
    }

    public SessionOpeningResponse opening(UserPrincipal principal, String sessionPublicId) {
        final ChatSessionRecord session = required(principal.userId(), sessionPublicId);
        return new SessionOpeningResponse(
                session.assistantPublicId(), session.assistantGreeting(), List.of());
    }

    public SessionSearchResponse search(UserPrincipal principal, SessionSearchQuery query) {
        final String keywordPattern = likePattern(query.keyword());
        final ChatSessionSearchCriteria criteria = new ChatSessionSearchCriteria(
                principal.userId(), keywordPattern,
                SEARCH_ASSISTANT_LIMIT, SEARCH_SESSION_LIMIT);
        return new SessionSearchResponse(
                sessionMapper.searchAssistants(criteria).stream()
                        .map(record -> new SessionSearchResponse.Assistant(
                                record.assistantId(), record.assistantKind(), record.name(),
                                record.roleSummary(), record.avatarUrl()))
                        .toList(),
                sessionMapper.searchSessions(criteria).stream()
                        .map(this::summary)
                        .toList());
    }

    public ChatSessionRecord requiredOwned(UserPrincipal principal, String sessionPublicId) {
        return required(principal.userId(), sessionPublicId);
    }

    public ChatSessionRecord requiredOwned(long userId, String sessionPublicId) {
        return required(userId, sessionPublicId);
    }

    private List<SessionListItemResponse> grouped(List<ChatSessionRecord> records) {
        final List<SessionListItemResponse> groups = new ArrayList<>();
        String currentAssistantId = null;
        AssistantType currentAssistantType = null;
        List<ChatSessionSummaryResponse> currentSessions = new ArrayList<>();
        for (ChatSessionRecord record : records) {
            if (currentAssistantId != null
                    && !currentAssistantId.equals(record.assistantPublicId())) {
                groups.add(new AssistantSessionGroupResponse(
                        currentAssistantId, currentAssistantType, currentSessions));
                currentSessions = new ArrayList<>();
            }
            currentAssistantId = record.assistantPublicId();
            currentAssistantType = record.assistantType();
            currentSessions.add(summary(record));
        }
        if (currentAssistantId != null) {
            groups.add(new AssistantSessionGroupResponse(
                    currentAssistantId, currentAssistantType, currentSessions));
        }
        return List.copyOf(groups);
    }

    private void validateListQuery(SessionListQuery query) {
        int modes = Boolean.TRUE.equals(query.grouped()) ? 1 : 0;
        modes += query.scope() == null ? 0 : 1;
        modes += query.assistantId() == null ? 0 : 1;
        if (modes != 1 || query.limit() != null && query.scope() == null) {
            throw new BusinessException(BusinessCode.COMMON_VALIDATION_FAILED,
                    "会话列表必须且只能指定 grouped=true、scope=RECENT 或 assistantId 之一");
        }
    }

    private ChatSessionRecord required(long userId, String sessionPublicId) {
        final ChatSessionRecord session = sessionMapper.findByUserAndPublicId(
                userId, sessionPublicId);
        if (session == null) {
            throw new BusinessException(BusinessCode.SESSION_NOT_FOUND, "会话不存在");
        }
        return session;
    }

    private ChatSessionSummaryResponse summary(ChatSessionRecord record) {
        return new ChatSessionSummaryResponse(
                record.publicId(), record.assistantPublicId(), record.assistantType(),
                record.assistantName(), record.assistantAvatarUrl(), record.title(),
                record.lastActiveAt(), record.pinned(), record.unfinishedTaskCount());
    }

    private String likePattern(String keyword) {
        return "%" + keyword
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_") + "%";
    }

    private BusinessException statusConflict(String message) {
        return new BusinessException(BusinessCode.SESSION_STATUS_CONFLICT, message);
    }
}
