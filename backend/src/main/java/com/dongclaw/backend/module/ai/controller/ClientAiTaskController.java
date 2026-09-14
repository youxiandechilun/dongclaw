package com.dongclaw.backend.module.ai.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.ai.model.request.client.CancelClientTaskRequest;
import com.dongclaw.backend.module.ai.model.request.client.ConfirmClientTaskRequest;
import com.dongclaw.backend.module.ai.model.request.client.CreateClientTaskRequest;
import com.dongclaw.backend.module.ai.model.response.client.ClientTaskResponses;
import com.dongclaw.backend.module.ai.service.task.client.ClientAiTaskService;
import com.dongclaw.backend.module.ai.service.task.client.ClientAiTaskExecutionService;
import com.dongclaw.backend.module.ai.service.task.client.ClientAiTaskWorker;
import com.dongclaw.backend.module.ai.service.task.client.ClientTaskStreamService;
import com.dongclaw.backend.module.ai.model.task.AiTaskStatus;
import com.dongclaw.backend.module.local.model.ClientLocalRequests;
import com.dongclaw.backend.module.local.model.ClientLocalActions;
import com.dongclaw.backend.module.local.service.ClientLocalCapabilityService;
import com.dongclaw.backend.module.local.service.ClientLocalActionService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.CacheControl;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

@Validated
@RestController
@RequestMapping("/api/client/v1/tasks")
public class ClientAiTaskController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final ClientAiTaskService taskService;
    private final ClientAiTaskExecutionService executionService;
    private final ClientAiTaskWorker taskWorker;
    private final ClientTaskStreamService streamService;
    private final ClientLocalCapabilityService localCapabilityService;
    private final ClientLocalActionService localActionService;

    public ClientAiTaskController(
            ClientAiTaskService taskService,
            ClientAiTaskExecutionService executionService,
            ClientAiTaskWorker taskWorker,
            ClientTaskStreamService streamService,
            ClientLocalCapabilityService localCapabilityService,
            ClientLocalActionService localActionService) {
        this.taskService = taskService;
        this.executionService = executionService;
        this.taskWorker = taskWorker;
        this.streamService = streamService;
        this.localCapabilityService = localCapabilityService;
        this.localActionService = localActionService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<ClientTaskResponses.Detail>> create(
            @Valid @RequestBody CreateClientTaskRequest request,
            @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 128) String key) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                taskService.create(RequestContext.user(), request, key)));
    }

    @GetMapping("/{taskId}/points-estimate")
    public ApiResponse<ClientTaskResponses.Estimate> estimate(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String taskId) {
        return ApiResponse.success(taskService.estimate(RequestContext.user(), taskId));
    }

    @PostMapping("/{taskId}/confirm")
    public ApiResponse<ClientTaskResponses.Detail> confirm(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String taskId,
            @Valid @RequestBody ConfirmClientTaskRequest request,
            @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 128) String key) {
        final var principal = RequestContext.user();
        final var confirmed = taskService.confirm(principal, taskId, request, key);
        if (confirmed.status() == AiTaskStatus.POINTS_RESERVED) {
            taskWorker.execute(principal, taskId);
        }
        return ApiResponse.success(taskService.detail(principal, taskId));
    }

    @GetMapping("/{taskId}/status")
    public ApiResponse<ClientTaskResponses.StatusPoll> status(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String taskId) {
        return ApiResponse.success(taskService.status(RequestContext.user(), taskId));
    }

    @GetMapping(path = "/{taskId}/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> events(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String taskId) {
        final ClientTaskResponses.Detail detail = taskService.detail(
                RequestContext.user(), taskId);
        final SseEmitter emitter = new SseEmitter(Duration.ofMinutes(10).toMillis());
        final AtomicReference<ClientTaskStreamService.Subscription> subscription =
                new AtomicReference<>();
        subscription.set(streamService.subscribe(taskId, event -> {
            final boolean sent = sendEvent(emitter, event);
            if (sent && event.type() == ClientTaskStreamService.EventType.PROVIDER_FINISHED) {
                emitter.complete();
                return false;
            }
            return sent;
        }));
        final Runnable close = () -> {
            final ClientTaskStreamService.Subscription current = subscription.getAndSet(null);
            if (current != null) {
                current.close();
            }
        };
        emitter.onCompletion(close);
        emitter.onTimeout(close);
        emitter.onError(ignored -> close.run());
        if (detail.status() == AiTaskStatus.CANCELLED
                || detail.status() == AiTaskStatus.SETTLED
                || streamService.snapshot(taskId).finished()) {
            emitter.complete();
        }
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noCache())
                .header("X-Accel-Buffering", "no")
                .body(emitter);
    }

    @GetMapping("/{taskId}")
    public ApiResponse<ClientTaskResponses.Detail> detail(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String taskId) {
        return ApiResponse.success(taskService.detail(RequestContext.user(), taskId));
    }

    @PostMapping("/{taskId}/cancel")
    public ApiResponse<ClientTaskResponses.Detail> cancel(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String taskId,
            @Valid @RequestBody CancelClientTaskRequest request) {
        return ApiResponse.success(taskService.cancel(RequestContext.user(), taskId, request));
    }

    @PostMapping("/{taskId}/retry")
    public ResponseEntity<ApiResponse<ClientTaskResponses.Detail>> retry(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String taskId,
            @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 128) String key) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                taskService.retry(RequestContext.user(), taskId, key)));
    }

    @GetMapping("/running")
    public ApiResponse<List<ClientTaskResponses.Running>> running() {
        return ApiResponse.success(taskService.running(RequestContext.user()));
    }

    @GetMapping("/{taskId}/local-actions")
    public ApiResponse<ClientLocalActions.Batch> localActions(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String taskId) {
        return ApiResponse.success(localActionService.batch(RequestContext.user(), taskId));
    }

    @PostMapping("/{taskId}/local-actions/complete")
    public ApiResponse<ClientTaskResponses.Detail> completeLocalActions(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String taskId,
            @Valid @RequestBody ClientLocalActions.CompleteRequest request) {
        final var principal = RequestContext.user();
        final var context = executionService.acceptLocal(principal, taskId, request);
        taskWorker.continueLocal(context);
        return ApiResponse.success(taskService.detail(principal, taskId));
    }

    @GetMapping("/permission-prompts/{promptId}")
    public ApiResponse<Void> permissionPrompt(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String promptId) {
        throw localCapabilityService.skillExecutionUnavailable();
    }

    @PostMapping("/permission-prompts/{promptId}/resolve")
    public ApiResponse<Void> resolvePermission(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String promptId,
            @Valid @RequestBody ClientLocalRequests.ResolveSkillPermission request,
            @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 128) String key) {
        throw localCapabilityService.skillExecutionUnavailable();
    }

    private boolean sendEvent(
            SseEmitter emitter, ClientTaskStreamService.StreamEvent event) {
        try {
            emitter.send(SseEmitter.event()
                    .id(Long.toString(event.revision()))
                    .name(event.type().name().toLowerCase())
                    .data(event));
            return true;
        } catch (IOException | RuntimeException exception) {
            return false;
        }
    }
}
