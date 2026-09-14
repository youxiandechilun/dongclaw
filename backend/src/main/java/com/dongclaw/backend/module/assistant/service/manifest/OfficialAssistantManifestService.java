package com.dongclaw.backend.module.assistant.service.manifest;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.security.TokenGenerator;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.assistant.mapper.OfficialAssistantManifestMapper;
import com.dongclaw.backend.module.assistant.model.manifest.OfficialAssistantManifestCreation;
import com.dongclaw.backend.module.assistant.model.manifest.OfficialAssistantManifestOperation;
import com.dongclaw.backend.module.assistant.model.manifest.OfficialAssistantManifestRecord;
import com.dongclaw.backend.module.assistant.model.manifest.OfficialAssistantManifestStatus;
import com.dongclaw.backend.module.assistant.model.official.OfficialAssistantRecord;
import com.dongclaw.backend.module.assistant.model.response.client.OfficialAssistantCatalogItemResponse;
import com.dongclaw.backend.module.assistant.model.response.client.OfficialAssistantCatalogResponse;
import com.dongclaw.backend.module.assistant.model.response.manifest.OfficialAssistantManifestResponse;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.service.AdminOperationLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

@Service
public class OfficialAssistantManifestService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final OfficialAssistantManifestMapper manifestMapper;
    private final AdminOperationLogService operationLogService;
    private final PublicIdGenerator publicIdGenerator;
    private final TokenGenerator tokenGenerator;

    public OfficialAssistantManifestService(
            OfficialAssistantManifestMapper manifestMapper,
            AdminOperationLogService operationLogService,
            PublicIdGenerator publicIdGenerator,
            TokenGenerator tokenGenerator) {
        this.manifestMapper = manifestMapper;
        this.operationLogService = operationLogService;
        this.publicIdGenerator = publicIdGenerator;
        this.tokenGenerator = tokenGenerator;
    }

    public OfficialAssistantManifestResponse active() {
        return response(requiredActive());
    }

    @Transactional
    public OfficialAssistantManifestResponse publish(
            String idempotencyKey,
            AdminPrincipal principal,
            String ipAddress) {
        final String keyHash = hashKey(idempotencyKey);
        final OfficialAssistantManifestRecord existing = manifestMapper.findByIdempotencyHash(keyHash);
        if (existing != null) {
            return idempotent(existing, OfficialAssistantManifestOperation.PUBLISH);
        }
        final List<Long> activeVersionIds = manifestMapper.lockActiveAssistantVersions();
        if (activeVersionIds.isEmpty()) {
            throw new BusinessException(BusinessCode.COMMON_VALIDATION_FAILED,
                    "至少发布一个官方 dong虾 后才能发布客户端清单");
        }
        final OfficialAssistantManifestCreation creation = creation(
                OfficialAssistantManifestOperation.PUBLISH, null, keyHash,
                tokenGenerator.hash("PUBLISH"), principal);
        final OfficialAssistantManifestRecord manifest = createClaim(creation);
        final int inserted = manifestMapper.insertCurrentActiveItems(manifest.id());
        if (inserted != activeVersionIds.size()) {
            throw new IllegalStateException("官方 dong虾 清单条目写入数量不一致");
        }
        activate(manifest.id());
        final OfficialAssistantManifestRecord completed = requiredByHash(keyHash);
        record(principal, AdminOperationEventType.OFFICIAL_ASSISTANT_MANIFEST_PUBLISHED,
                completed.publicId(), ipAddress);
        return response(completed);
    }

    @Transactional
    public OfficialAssistantManifestResponse rollback(
            String idempotencyKey,
            AdminPrincipal principal,
            String ipAddress) {
        final String keyHash = hashKey(idempotencyKey);
        final OfficialAssistantManifestRecord existing = manifestMapper.findByIdempotencyHash(keyHash);
        if (existing != null) {
            return idempotent(existing, OfficialAssistantManifestOperation.ROLLBACK);
        }
        manifestMapper.lockActiveAssistantVersions();
        requiredActive();
        final OfficialAssistantManifestRecord source = manifestMapper.findLatestHistorical();
        if (source == null) {
            throw new BusinessException(BusinessCode.ASSISTANT_STATUS_CONFLICT,
                    "没有可回滚的历史官方 dong虾 清单");
        }
        final OfficialAssistantManifestCreation creation = creation(
                OfficialAssistantManifestOperation.ROLLBACK, source.id(), keyHash,
                tokenGenerator.hash("ROLLBACK:" + source.publicId()), principal);
        final OfficialAssistantManifestRecord manifest = createClaim(creation);
        final int copied = manifestMapper.copyItems(source.id(), manifest.id());
        if (copied != source.assistantCount()) {
            throw new IllegalStateException("官方 dong虾 历史清单复制数量不一致");
        }
        activate(manifest.id());
        final OfficialAssistantManifestRecord completed = requiredByHash(keyHash);
        record(principal, AdminOperationEventType.OFFICIAL_ASSISTANT_MANIFEST_ROLLED_BACK,
                completed.publicId(), ipAddress);
        return response(completed);
    }

    public OfficialAssistantCatalogResponse catalog() {
        final OfficialAssistantManifestRecord manifest = requiredActive();
        final List<OfficialAssistantCatalogItemResponse> items = manifestMapper
                .findActiveCatalogItems().stream().map(this::catalogItem).toList();
        return new OfficialAssistantCatalogResponse(
                Long.toString(manifest.manifestVersion()), items, manifest.publishedAt());
    }

    private OfficialAssistantManifestRecord createClaim(
            OfficialAssistantManifestCreation creation) {
        if (manifestMapper.insert(creation) != 1) {
            throw new IllegalStateException("官方 dong虾 清单写入异常");
        }
        return requiredByHash(creation.idempotencyKeyHash());
    }

    private void activate(long manifestId) {
        manifestMapper.deactivateCurrent();
        if (manifestMapper.activate(manifestId) != 1) {
            throw new IllegalStateException("官方 dong虾 清单生效异常");
        }
    }

    private OfficialAssistantManifestCreation creation(
            OfficialAssistantManifestOperation operation,
            Long sourceId,
            String keyHash,
            String fingerprint,
            AdminPrincipal principal) {
        final long version = manifestMapper.maxVersionForUpdate() + 1;
        return new OfficialAssistantManifestCreation(
                publicIdGenerator.generate(), version, OfficialAssistantManifestStatus.PROCESSING,
                operation, sourceId, keyHash, fingerprint, principal.administratorId(),
                OffsetDateTime.now(BUSINESS_ZONE));
    }

    private OfficialAssistantManifestResponse idempotent(
            OfficialAssistantManifestRecord existing,
            OfficialAssistantManifestOperation expected) {
        if (existing.operationType() != expected) {
            throw new BusinessException(BusinessCode.COMMON_IDEMPOTENCY_CONFLICT,
                    "幂等键已经用于其他官方 dong虾 清单操作");
        }
        return response(existing);
    }

    private OfficialAssistantManifestRecord requiredActive() {
        final OfficialAssistantManifestRecord manifest = manifestMapper.findActive();
        if (manifest == null) {
            throw new BusinessException(BusinessCode.ASSISTANT_NOT_FOUND,
                    "尚未发布官方 dong虾 客户端清单");
        }
        return manifest;
    }

    private OfficialAssistantManifestRecord requiredByHash(String hash) {
        final OfficialAssistantManifestRecord manifest = manifestMapper.findByIdempotencyHash(hash);
        if (manifest == null) {
            throw new IllegalStateException("官方 dong虾 清单写入后不可见");
        }
        return manifest;
    }

    private String hashKey(String value) {
        if (value == null || value.isBlank() || value.length() > 128) {
            throw new BusinessException(BusinessCode.COMMON_VALIDATION_FAILED,
                    "Idempotency-Key 长度必须在 1 到 128 之间");
        }
        return tokenGenerator.hash(value.strip());
    }

    private OfficialAssistantManifestResponse response(OfficialAssistantManifestRecord record) {
        return new OfficialAssistantManifestResponse(
                record.publicId(), Long.toString(record.manifestVersion()), record.status(),
                record.operationType(), record.rollbackSourcePublicId(),
                Long.toString(record.assistantCount()), record.publishedAt());
    }

    private OfficialAssistantCatalogItemResponse catalogItem(OfficialAssistantRecord record) {
        return new OfficialAssistantCatalogItemResponse(
                record.assistantPublicId(), record.assistantCode(), record.name(),
                record.roleSummary(), record.avatarUrl(),
                Long.toString(record.avatarResourceVersion()), record.sortOrder(), true);
    }

    private void record(
            AdminPrincipal principal,
            AdminOperationEventType event,
            String publicId,
            String ipAddress) {
        operationLogService.recordSuccess(
                principal.administratorId(), event, AdminResourceType.OFFICIAL_ASSISTANT,
                publicId, ipAddress);
    }
}
