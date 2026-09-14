package com.dongclaw.backend.module.avatar.model.request.admin;

import jakarta.validation.constraints.Size;

public record AvatarReviewDecisionRequest(
        @Size(max = 255) String reason) {
}
