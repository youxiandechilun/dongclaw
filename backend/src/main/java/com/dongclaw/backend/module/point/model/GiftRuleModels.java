package com.dongclaw.backend.module.point.model;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;

public final class GiftRuleModels {
    private GiftRuleModels() {
    }

    public enum Type { REGISTRATION, ACTIVITY }
    public enum Status { DRAFT, PUBLISHED, SUPERSEDED }

    public record Create(
            @NotBlank @Pattern(regexp = "[A-Z][A-Z0-9_]{1,63}") String ruleKey,
            @NotNull Type type, @NotBlank @Size(max = 128) String name,
            @NotNull @Min(1) Long giftPoints, OffsetDateTime startsAt,
            OffsetDateTime endsAt, @NotNull @Min(1) Integer perUserLimit) {
    }

    public record Record(
            long id, String publicId, String ruleKey, long ruleVersion,
            Type ruleType, String name, long giftPoints, OffsetDateTime startsAt,
            OffsetDateTime endsAt, int perUserLimit, Status status,
            OffsetDateTime publishedAt, long createdBy, long version,
            OffsetDateTime createdAt, OffsetDateTime updatedAt) {
    }

    public record Response(
            String ruleId, String ruleKey, String ruleVersion, Type type,
            String name, String giftPoints, OffsetDateTime startsAt,
            OffsetDateTime endsAt, int perUserLimit, Status status,
            OffsetDateTime publishedAt, String version,
            OffsetDateTime createdAt, OffsetDateTime updatedAt) {
    }
}
