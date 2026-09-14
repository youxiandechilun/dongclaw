package com.dongclaw.backend.module.supportrequest.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.supportrequest.model.ServiceRequestRequests;
import com.dongclaw.backend.module.supportrequest.model.ServiceRequestResponses;
import com.dongclaw.backend.module.supportrequest.service.UserServiceRequestService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/client/v1/settings")
public class ClientCancellationRequestController {

    private final UserServiceRequestService requestService;

    public ClientCancellationRequestController(UserServiceRequestService requestService) {
        this.requestService = requestService;
    }

    @PostMapping("/cancellation-requests")
    public ResponseEntity<ApiResponse<ServiceRequestResponses.CancellationResult>> cancel(
            @Valid @RequestBody ServiceRequestRequests.Cancellation request,
            @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 128)
            String idempotencyKey) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                requestService.requestCancellation(
                        RequestContext.user(), request, idempotencyKey)));
    }
}
