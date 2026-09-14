package com.dongclaw.backend.module.system.service;

import com.dongclaw.backend.module.system.mapper.SystemStatusMapper;
import com.dongclaw.backend.module.exception.mapper.SystemExceptionMapper;
import com.dongclaw.backend.module.system.model.HealthStatus;
import com.dongclaw.backend.module.system.model.SystemStatusEnums;
import com.dongclaw.backend.module.system.model.SystemStatusRecords;
import com.dongclaw.backend.module.system.model.SystemStatusResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

@Service
public class SystemStatusService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final SystemStatusMapper statusMapper;
    private final SystemExceptionMapper exceptionMapper;
    private final String backendVersion;

    public SystemStatusService(
            SystemStatusMapper statusMapper,
            SystemExceptionMapper exceptionMapper,
            @Value("${spring.application.version:development}") String backendVersion) {
        this.statusMapper = statusMapper;
        this.exceptionMapper = exceptionMapper;
        this.backendVersion = backendVersion;
    }

    public List<SystemStatusResponse> status() {
        final OffsetDateTime checkedAt = OffsetDateTime.now(BUSINESS_ZONE);
        final List<SystemStatusResponse> responses = new ArrayList<>();
        responses.add(response(
                SystemStatusEnums.Dependency.BACKEND_API, SystemStatusEnums.Status.UP,
                checkedAt, 0L, checkedAt, 0));

        final long startedAt = System.nanoTime();
        final List<SystemStatusRecords.Evidence> evidence;
        try {
            if (statusMapper.ping() != 1) {
                throw new IllegalStateException("MySQL 探测结果异常");
            }
            evidence = statusMapper.dependencyEvidence();
            responses.add(response(
                    SystemStatusEnums.Dependency.MYSQL, SystemStatusEnums.Status.UP,
                    checkedAt, elapsedMillis(startedAt), checkedAt, 0));
        } catch (RuntimeException exception) {
            responses.add(response(
                    SystemStatusEnums.Dependency.MYSQL, SystemStatusEnums.Status.DOWN,
                    checkedAt, elapsedMillis(startedAt), null, 1));
            appendUnavailableDependencies(responses, checkedAt);
            return List.copyOf(responses);
        }

        for (SystemStatusEnums.Dependency dependency : managedDependencies()) {
            final SystemStatusRecords.Evidence item = find(evidence, dependency);
            if (item == null) {
                responses.add(response(
                        dependency, SystemStatusEnums.Status.NOT_CONFIGURED,
                        checkedAt, null, null, 0));
                continue;
            }
            responses.add(response(
                    dependency, resolveStatus(item), checkedAt, item.latencyMs(),
                    item.lastSucceededAt(), item.failureCount(),
                    dependency == SystemStatusEnums.Dependency.RECENT_ERRORS
                            ? exceptionMapper.latestOpenPublicId() : null));
        }
        return List.copyOf(responses);
    }

    public HealthStatus readiness() {
        final OffsetDateTime checkedAt = OffsetDateTime.now(BUSINESS_ZONE);
        try {
            return new HealthStatus(
                    "dongclaw-backend", statusMapper.ping() == 1 ? "UP" : "DOWN", checkedAt);
        } catch (RuntimeException exception) {
            return new HealthStatus("dongclaw-backend", "DOWN", checkedAt);
        }
    }

    private SystemStatusEnums.Status resolveStatus(SystemStatusRecords.Evidence evidence) {
        if (evidence.dependency() == SystemStatusEnums.Dependency.RECENT_ERRORS) {
            return evidence.failureCount() == 0
                    ? SystemStatusEnums.Status.UP : SystemStatusEnums.Status.DEGRADED;
        }
        if (evidence.configuredCount() == 0) {
            return SystemStatusEnums.Status.NOT_CONFIGURED;
        }
        if (evidence.healthyCount() == 0) {
            return SystemStatusEnums.Status.DOWN;
        }
        if (evidence.failureCount() > 0
                || evidence.healthyCount() < evidence.configuredCount()) {
            return SystemStatusEnums.Status.DEGRADED;
        }
        return SystemStatusEnums.Status.UP;
    }

    private SystemStatusRecords.Evidence find(
            List<SystemStatusRecords.Evidence> evidence,
            SystemStatusEnums.Dependency dependency) {
        return evidence.stream()
                .filter(item -> item.dependency() == dependency)
                .findFirst().orElse(null);
    }

    private void appendUnavailableDependencies(
            List<SystemStatusResponse> responses, OffsetDateTime checkedAt) {
        for (SystemStatusEnums.Dependency dependency : managedDependencies()) {
            responses.add(response(
                    dependency, SystemStatusEnums.Status.DOWN,
                    checkedAt, null, null, 1));
        }
    }

    private List<SystemStatusEnums.Dependency> managedDependencies() {
        return List.of(
                SystemStatusEnums.Dependency.AI_SERVICE_CONNECTION,
                SystemStatusEnums.Dependency.PAYMENT_CALLBACK,
                SystemStatusEnums.Dependency.AI_CREATION_WIZARD,
                SystemStatusEnums.Dependency.IMAGE_MODEL,
                SystemStatusEnums.Dependency.VIDEO_MODEL,
                SystemStatusEnums.Dependency.SMS_SERVICE,
                SystemStatusEnums.Dependency.WECHAT_LOGIN_CALLBACK,
                SystemStatusEnums.Dependency.WECHAT_PAY,
                SystemStatusEnums.Dependency.ALIPAY,
                SystemStatusEnums.Dependency.CHAT_CHANNEL,
                SystemStatusEnums.Dependency.SKILL_MARKETPLACE,
                SystemStatusEnums.Dependency.CLIENT_RELEASE_SERVICE,
                SystemStatusEnums.Dependency.RECENT_ERRORS);
    }

    private SystemStatusResponse response(
            SystemStatusEnums.Dependency dependency, SystemStatusEnums.Status status,
            OffsetDateTime checkedAt, Long latencyMs, OffsetDateTime lastSucceededAt,
            long failures) {
        return response(dependency, status, checkedAt, latencyMs, lastSucceededAt, failures, null);
    }

    private SystemStatusResponse response(
            SystemStatusEnums.Dependency dependency, SystemStatusEnums.Status status,
            OffsetDateTime checkedAt, Long latencyMs, OffsetDateTime lastSucceededAt,
            long failures, String exceptionId) {
        return new SystemStatusResponse(
                dependency, status, checkedAt,
                latencyMs == null ? null : Long.toString(latencyMs),
                lastSucceededAt, Long.toString(failures), exceptionId, backendVersion);
    }

    private long elapsedMillis(long startedAt) {
        return Math.max(0, (System.nanoTime() - startedAt) / 1_000_000L);
    }
}
