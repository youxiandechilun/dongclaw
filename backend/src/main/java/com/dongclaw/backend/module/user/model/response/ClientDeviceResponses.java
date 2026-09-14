package com.dongclaw.backend.module.user.model.response;

import java.time.OffsetDateTime;
import java.util.List;

public final class ClientDeviceResponses {

    private ClientDeviceResponses() {
    }

    public enum BindingStatus {
        UNBOUND,
        ACTIVE,
        FROZEN,
        CONFLICT
    }

    public record Descriptor(
            String maskedSerialNumber,
            String capacityBytes,
            String freeBytes,
            boolean verified) {
    }

    public record Binding(
            String bindingId,
            BindingStatus status,
            Descriptor device,
            OffsetDateTime boundAt,
            OffsetDateTime lastActiveAt) {
    }

    public record Conflict(
            Descriptor currentDevice,
            Descriptor boundDevice,
            OffsetDateTime boundDeviceLastActiveAt) {
    }

    public record AuthorizationCheck(
            boolean authorized,
            BindingStatus status,
            OffsetDateTime checkedAt) {
    }

    public record LoginDevice(
            String bindingId,
            String maskedSerialNumber,
            OffsetDateTime lastActiveAt,
            boolean current) {
    }

    public record LoginDevices(List<LoginDevice> items) {

        public LoginDevices {
            items = List.copyOf(items);
        }
    }
}
