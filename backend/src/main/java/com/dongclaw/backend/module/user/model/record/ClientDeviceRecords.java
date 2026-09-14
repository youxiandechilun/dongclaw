package com.dongclaw.backend.module.user.model.record;

import com.dongclaw.backend.module.user.model.enums.DeviceBindingStatus;
import com.dongclaw.backend.module.user.model.enums.DeviceStatus;

import java.time.OffsetDateTime;

public final class ClientDeviceRecords {

    private ClientDeviceRecords() {
    }

    public record Device(
            long id,
            String publicId,
            String factoryCode,
            DeviceStatus status) {
    }

    public record Binding(
            long id,
            String publicId,
            long userId,
            String userPublicId,
            long deviceId,
            String devicePublicId,
            String factoryCode,
            DeviceBindingStatus status,
            DeviceStatus deviceStatus,
            OffsetDateTime boundAt,
            OffsetDateTime unboundAt,
            OffsetDateTime frozenAt,
            OffsetDateTime lastVerifiedAt,
            String bindIdempotencyKeyHash,
            String bindRequestFingerprint,
            String unbindIdempotencyKeyHash,
            String unbindRequestFingerprint,
            long version) {
    }

    public record Conflict(
            String conflictId,
            long userId,
            long candidateDeviceId,
            String candidateDevicePublicId,
            String candidateFactoryCode,
            DeviceStatus candidateDeviceStatus,
            long sourceBindingId,
            String sourceBindingPublicId,
            String sourceDevicePublicId,
            String sourceFactoryCode,
            DeviceStatus sourceDeviceStatus,
            OffsetDateTime sourceLastVerifiedAt) {
    }

    public record RebindingApproval(
            long id,
            long sourceBindingId,
            long version) {
    }

    public record BindingCreation(
            String publicId,
            long userId,
            long deviceId,
            String bindIdempotencyKeyHash,
            String bindRequestFingerprint,
            OffsetDateTime lastVerifiedAt) {
    }

    public record ConflictCreation(
            String publicId,
            long userId,
            long candidateDeviceId,
            long sourceBindingId) {
    }

    public record UnbindCommand(
            long id,
            long version,
            OffsetDateTime unboundAt,
            String idempotencyKeyHash,
            String requestFingerprint) {
    }
}
