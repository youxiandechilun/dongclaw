package com.dongclaw.backend.module.conversation.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.conversation.model.request.message.MessagePageQuery;
import com.dongclaw.backend.module.conversation.model.request.message.MessageContentAcknowledgementRequest;
import com.dongclaw.backend.module.conversation.model.request.message.SendMessageRequest;
import com.dongclaw.backend.module.conversation.model.request.session.CreateSessionRequest;
import com.dongclaw.backend.module.conversation.model.request.session.PinSessionRequest;
import com.dongclaw.backend.module.conversation.model.request.session.RenameSessionRequest;
import com.dongclaw.backend.module.conversation.model.request.session.SessionListQuery;
import com.dongclaw.backend.module.conversation.model.request.session.SessionSearchQuery;
import com.dongclaw.backend.module.conversation.model.response.message.MessagePageResponse;
import com.dongclaw.backend.module.conversation.model.response.message.MessageContentAcknowledgementResponse;
import com.dongclaw.backend.module.conversation.model.response.message.SendMessageResultResponse;
import com.dongclaw.backend.module.conversation.model.response.session.ChatSessionSummaryResponse;
import com.dongclaw.backend.module.conversation.model.response.session.SessionListItemResponse;
import com.dongclaw.backend.module.conversation.model.response.session.SessionOpeningResponse;
import com.dongclaw.backend.module.conversation.model.response.session.SessionContextResponse;
import com.dongclaw.backend.module.conversation.model.response.session.SessionSearchResponse;
import com.dongclaw.backend.module.conversation.service.ClientMessageService;
import com.dongclaw.backend.module.conversation.service.ClientSessionService;
import com.dongclaw.backend.module.conversation.service.context.ClientSessionContextService;
import com.dongclaw.backend.module.ai.service.task.client.ClientAiTaskService;
import com.dongclaw.backend.module.local.service.ClientLocalCapabilityService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Validated
@RestController
@RequestMapping("/api/client/v1/sessions")
public class ClientConversationController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final ClientSessionService sessionService;
    private final ClientMessageService messageService;
    private final ClientAiTaskService taskService;
    private final ClientLocalCapabilityService localCapabilityService;
    private final ClientSessionContextService contextService;

    public ClientConversationController(
            ClientSessionService sessionService,
            ClientMessageService messageService,
            ClientAiTaskService taskService,
            ClientLocalCapabilityService localCapabilityService,
            ClientSessionContextService contextService) {
        this.sessionService = sessionService;
        this.messageService = messageService;
        this.taskService = taskService;
        this.localCapabilityService = localCapabilityService;
        this.contextService = contextService;
    }

    @GetMapping
    public ApiResponse<List<SessionListItemResponse>> list(@Valid SessionListQuery query) {
        return ApiResponse.success(sessionService.list(RequestContext.user(), query));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<ChatSessionSummaryResponse>> create(
            @Valid @RequestBody CreateSessionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                sessionService.create(RequestContext.user(), request)));
    }

    @GetMapping("/search")
    public ApiResponse<SessionSearchResponse> search(@Valid SessionSearchQuery query) {
        return ApiResponse.success(sessionService.search(RequestContext.user(), query));
    }

    @GetMapping("/{sessionId}")
    public ApiResponse<ChatSessionSummaryResponse> detail(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String sessionId) {
        return ApiResponse.success(sessionService.detail(RequestContext.user(), sessionId));
    }

    @PatchMapping("/{sessionId}/title")
    public ApiResponse<ChatSessionSummaryResponse> rename(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String sessionId,
            @Valid @RequestBody RenameSessionRequest request) {
        return ApiResponse.success(sessionService.rename(
                RequestContext.user(), sessionId, request.title()));
    }

    @DeleteMapping("/{sessionId}")
    public ApiResponse<Void> delete(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String sessionId) {
        sessionService.delete(RequestContext.user(), sessionId);
        return ApiResponse.success(null);
    }

    @PatchMapping("/{sessionId}/pin")
    public ApiResponse<ChatSessionSummaryResponse> pin(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String sessionId,
            @Valid @RequestBody PinSessionRequest request) {
        return ApiResponse.success(sessionService.pin(
                RequestContext.user(), sessionId, request.pinned()));
    }

    @GetMapping("/{sessionId}/opening")
    public ApiResponse<SessionOpeningResponse> opening(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String sessionId) {
        return ApiResponse.success(sessionService.opening(RequestContext.user(), sessionId));
    }

    @PostMapping("/{sessionId}/interrupt")
    public ApiResponse<Void> interrupt(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String sessionId) {
        taskService.interruptSession(RequestContext.user(), sessionId);
        return ApiResponse.success(null);
    }

    @GetMapping("/{sessionId}/context")
    public ApiResponse<SessionContextResponse> context(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String sessionId) {
        return ApiResponse.success(contextService.status(
                RequestContext.user().userId(), sessionId));
    }

    @PostMapping("/{sessionId}/context/compact")
    public ApiResponse<SessionContextResponse> compactContext(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String sessionId) {
        return ApiResponse.success(contextService.compact(
                RequestContext.user().userId(), sessionId));
    }

    @PostMapping("/{sessionId}/export")
    public ApiResponse<Void> export(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String sessionId) {
        sessionService.requiredOwned(RequestContext.user(), sessionId);
        throw localCapabilityService.localFileUnavailable();
    }

    @GetMapping("/{sessionId}/messages")
    public ApiResponse<MessagePageResponse> messages(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String sessionId,
            @Valid MessagePageQuery query) {
        return ApiResponse.success(messageService.page(RequestContext.user(), sessionId, query));
    }

    @PostMapping("/{sessionId}/messages")
    public ResponseEntity<ApiResponse<SendMessageResultResponse>> sendMessage(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String sessionId,
            @Valid @RequestBody SendMessageRequest request,
            @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 128)
            String idempotencyKey) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                messageService.send(
                        RequestContext.user(), sessionId, request, idempotencyKey)));
    }

    @PostMapping("/{sessionId}/messages/content-acknowledgements")
    public ApiResponse<MessageContentAcknowledgementResponse> acknowledgeMessageContents(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String sessionId,
            @Valid @RequestBody MessageContentAcknowledgementRequest request) {
        return ApiResponse.success(messageService.acknowledgeContents(
                RequestContext.user(), sessionId, request));
    }
}
