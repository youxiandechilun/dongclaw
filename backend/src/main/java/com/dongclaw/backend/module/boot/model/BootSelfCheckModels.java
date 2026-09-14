package com.dongclaw.backend.module.boot.model;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;
import java.util.List;

public final class BootSelfCheckModels {

    public static final int LOCAL_RESULT_COUNT = 12;

    private BootSelfCheckModels() {
    }

    public enum ItemKey {
        DEVICE_AUTHORIZATION,
        PORTABLE_ROOT,
        WORKSPACE_WRITABLE,
        RESULT_STORAGE,
        FREE_SPACE,
        CLIENT_COMPONENTS,
        FILE_INTEGRITY,
        PYTHON_RUNTIME,
        RIPGREP,
        OFFICE_PYTHON_PACKAGES,
        MEDIA_TOOLS,
        TOOL_INTEGRITY,
        NETWORK_SERVICE
    }

    public enum State {
        PENDING, RUNNING, PASSED, WARNING, FAILED, SKIPPED
    }

    public record LocalResult(
            @NotNull ItemKey key,
            @NotNull State state,
            @Size(max = 2000) String technicalDetail) {
    }

    public record Request(
            @Size(max = 256) String deviceFingerprint,
            @Valid @NotNull @Size(max = LOCAL_RESULT_COUNT) List<LocalResult> localResults) {
        public Request {
            localResults = localResults == null ? null : List.copyOf(localResults);
        }
    }

    public record Item(
            ItemKey key, String label, State state,
            String summary, String technicalDetail,
            List<String> suggestedActions) {
        public Item {
            suggestedActions = List.copyOf(suggestedActions);
        }
    }

    public record Capability(String key, String label, boolean available) {
    }

    public record Report(
            OffsetDateTime checkedAt, List<Item> items,
            List<Capability> capabilities, boolean allPassed,
            String diagnosticText) {
        public Report {
            items = List.copyOf(items);
            capabilities = List.copyOf(capabilities);
        }
    }
}
