package com.dongclaw.backend.module.local.model;

import com.dongclaw.backend.common.api.SortDirection;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;

public final class ClientLocalRequests {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private ClientLocalRequests() {
    }

    public record ResultQuery(
            @NotNull @Min(1) Integer pageNo,
            @NotNull @Min(1) @Max(100) Integer pageSize,
            @Size(max = 128) String keyword,
            ResultFileKind fileKind,
            @Pattern(regexp = PUBLIC_ID_PATTERN) String assistantId,
            @Pattern(regexp = PUBLIC_ID_PATTERN) String sessionId,
            OffsetDateTime createdFrom,
            OffsetDateTime createdTo,
            ResultSortField sortBy,
            SortDirection sortDirection) {

        @AssertTrue(message = "createdFrom 不能晚于 createdTo")
        public boolean isTimeRangeValid() {
            return createdFrom == null || createdTo == null || !createdFrom.isAfter(createdTo);
        }
    }

    public record ReferenceResult(
            @NotBlank @Pattern(regexp = PUBLIC_ID_PATTERN) String fileId,
            @NotBlank @Pattern(regexp = PUBLIC_ID_PATTERN) String targetSessionId,
            @AssertTrue boolean isolationBreachAcknowledged,
            boolean suppressFuturePrompt) {
    }

    public record AvatarCandidates(
            @NotBlank @Pattern(regexp = PUBLIC_ID_PATTERN) String wizardSessionId,
            @Size(max = 500) String creativeDirection) {

        public AvatarCandidates {
            creativeDirection = creativeDirection == null
                    ? null : creativeDirection.strip();
        }
    }

    public record ResolveSkillPermission(
            @NotBlank @Pattern(regexp = PUBLIC_ID_PATTERN) String promptId,
            boolean granted,
            boolean rememberForSession) {
    }

    public enum ResultFileKind {
        WORD, EXCEL, PPT, PDF, IMAGE, VIDEO, CODE, OTHER
    }

    public enum ResultSortField {
        CREATED_AT, FILE_NAME, SIZE
    }
}
