package com.dongclaw.backend.module.content.service;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.common.web.UserPrincipal;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.service.AdminOperationLogService;
import com.dongclaw.backend.module.content.mapper.LegalDocumentMapper;
import com.dongclaw.backend.module.content.model.ContentCommands;
import com.dongclaw.backend.module.content.model.ContentEnums;
import com.dongclaw.backend.module.content.model.ContentRecords;
import com.dongclaw.backend.module.content.model.ContentRequests;
import com.dongclaw.backend.module.content.model.ContentResponses;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class LegalDocumentService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final LegalDocumentMapper documentMapper;
    private final AdminOperationLogService operationLogService;
    private final PublicIdGenerator publicIdGenerator;

    public LegalDocumentService(
            LegalDocumentMapper documentMapper,
            AdminOperationLogService operationLogService,
            PublicIdGenerator publicIdGenerator) {
        this.documentMapper = documentMapper;
        this.operationLogService = operationLogService;
        this.publicIdGenerator = publicIdGenerator;
    }

    public PageResult<ContentResponses.AdminLegal> page(PageQuery query) {
        final long total = documentMapper.count();
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        return PageResult.of(documentMapper.page(query.pageSize(), query.offset())
                        .stream().map(this::adminResponse).toList(),
                query.pageNo(), query.pageSize(), total);
    }

    public ContentResponses.AdminLegal detail(String documentId) {
        return adminResponse(required(documentId));
    }

    @Transactional
    public ContentResponses.AdminLegal create(
            ContentRequests.CreateLegal request,
            AdminPrincipal principal, String ipAddress) {
        validateHtml(request.bodyHtml());
        final String documentId = publicIdGenerator.generate();
        try {
            if (documentMapper.insert(new ContentCommands.CreateLegal(
                    documentId, request.documentKey(), request.type(), request.version().strip(),
                    request.title().strip(), request.summary().strip(), request.bodyHtml().strip(),
                    request.requiresReconfirmation(), normalized(request.minimumClientVersion()),
                    request.audience(), request.effectiveAt(), principal.administratorId())) != 1) {
                throw new IllegalStateException("协议版本写入异常");
            }
        } catch (org.springframework.dao.DuplicateKeyException exception) {
            throw new BusinessException(
                    BusinessCode.LEGAL_DOCUMENT_PUBLISH_NOT_ALLOWED, "相同文档键和版本已经存在");
        }
        record(principal, AdminOperationEventType.LEGAL_DOCUMENT_CREATED, documentId, ipAddress);
        return detail(documentId);
    }

    @Transactional
    public ContentResponses.AdminLegal update(
            String documentId, ContentRequests.UpdateLegal request,
            AdminPrincipal principal, String ipAddress) {
        validateHtml(request.bodyHtml());
        final ContentRecords.LegalDocument current = required(documentId);
        if (current.status() != ContentEnums.LegalStatus.DRAFT) {
            throw publishNotAllowed("只有协议草稿可以修改");
        }
        if (documentMapper.update(
                current.id(), parseVersion(request.lockVersion()), request.title().strip(),
                request.summary().strip(), request.bodyHtml().strip(),
                request.requiresReconfirmation(), normalized(request.minimumClientVersion()),
                request.audience(), request.effectiveAt()) != 1) {
            throw versionConflict();
        }
        record(principal, AdminOperationEventType.LEGAL_DOCUMENT_UPDATED, documentId, ipAddress);
        return detail(documentId);
    }

    @Transactional
    public ContentResponses.AdminLegal publish(
            String documentId, AdminPrincipal principal, String ipAddress) {
        final ContentRecords.LegalDocument current = required(documentId);
        if (current.status() != ContentEnums.LegalStatus.DRAFT) {
            throw publishNotAllowed("只有协议草稿可以提交发布");
        }
        if (documentMapper.markReady(current.id(), current.version()) != 1) {
            throw versionConflict();
        }
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        if (!current.effectiveAt().isAfter(now)) {
            activate(current.id(), current.documentKey(), now);
        }
        record(principal, AdminOperationEventType.LEGAL_DOCUMENT_PUBLISHED, documentId, ipAddress);
        return detail(documentId);
    }

    @Scheduled(fixedDelayString = "PT1M")
    @Transactional
    public void activateDueDocuments() {
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        for (ContentRecords.LegalDocument document : documentMapper.due(now)) {
            activate(document.id(), document.documentKey(), now);
        }
    }

    public List<ContentResponses.AgreementSummary> requiredAgreements(UserPrincipal principal) {
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        final List<ContentRecords.RequiredAgreement> agreements = principal == null
                ? documentMapper.requiredForAnonymous(now)
                : documentMapper.required(principal.userId(), now);
        return agreements.stream()
                .map(item -> new ContentResponses.AgreementSummary(
                        item.documentKey(), item.title(), item.documentVersion(),
                        item.acceptedExactCount() == 0
                                && (item.requiresReconfirmation() || item.acceptedAnyCount() == 0)))
                .toList();
    }

    public ContentResponses.LegalDocument published(String documentKey) {
        final ContentRecords.LegalDocument document = documentMapper.published(
                documentKey, OffsetDateTime.now(BUSINESS_ZONE));
        if (document == null) {
            throw new BusinessException(BusinessCode.LEGAL_DOCUMENT_NOT_FOUND, "当前协议文档不存在");
        }
        return new ContentResponses.LegalDocument(
                document.documentKey(), document.title(), document.documentVersion(),
                document.effectiveAt(), document.bodyHtml());
    }

    @Transactional
    public void accept(UserPrincipal principal, ContentRequests.AcceptAgreements request) {
        final Set<String> keys = new HashSet<>();
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        for (ContentRequests.Acceptance acceptance : request.acceptances()) {
            if (!keys.add(acceptance.documentKey())) {
                throw new BusinessException(
                        BusinessCode.COMMON_VALIDATION_FAILED, "协议接受列表包含重复文档键");
            }
            final ContentRecords.LegalDocument document = documentMapper.published(
                    acceptance.documentKey(), now);
            if (document == null || !document.documentVersion().equals(acceptance.version())) {
                throw new BusinessException(
                        BusinessCode.LEGAL_DOCUMENT_NOT_FOUND, "接受的协议不是当前生效版本");
            }
            documentMapper.accept(
                    publicIdGenerator.generate(), principal.userId(),
                    acceptance.documentKey(), acceptance.version(), now);
        }
    }

    private void activate(long id, String documentKey, OffsetDateTime now) {
        documentMapper.supersedePublished(documentKey, now);
        if (documentMapper.activate(id, now) != 1) {
            throw new IllegalStateException("待生效协议版本激活异常");
        }
    }

    private ContentRecords.LegalDocument required(String documentId) {
        final ContentRecords.LegalDocument document = documentMapper.find(documentId);
        if (document == null) {
            throw new BusinessException(BusinessCode.LEGAL_DOCUMENT_NOT_FOUND, "协议版本不存在");
        }
        return document;
    }

    private ContentResponses.AdminLegal adminResponse(ContentRecords.LegalDocument document) {
        return new ContentResponses.AdminLegal(
                document.publicId(), document.documentKey(), document.documentType(),
                document.documentVersion(), document.title(), document.summary(),
                document.bodyHtml(), document.effectiveAt(), document.requiresReconfirmation(),
                document.minimumClientVersion(), document.status(), document.audience(),
                Long.toString(document.version()), document.publishedAt(),
                document.createdAt(), document.updatedAt());
    }

    private void validateHtml(String html) {
        final String lower = html.toLowerCase(Locale.ROOT);
        if (lower.contains("<script") || lower.contains("<iframe")
                || lower.contains("<object") || lower.contains("<embed")
                || lower.contains("javascript:")
                || lower.matches("(?s).*\\son[a-z]+\\s*=.*")) {
            throw new BusinessException(
                    BusinessCode.COMMON_VALIDATION_FAILED, "协议正文包含不允许的可执行 HTML");
        }
    }

    private long parseVersion(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException exception) {
            throw new BusinessException(BusinessCode.COMMON_VALIDATION_FAILED, "乐观锁版本无效");
        }
    }

    private String normalized(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private void record(
            AdminPrincipal principal, AdminOperationEventType event,
            String documentId, String ipAddress) {
        operationLogService.recordSuccess(
                principal.administratorId(), event, AdminResourceType.LEGAL_DOCUMENT,
                documentId, ipAddress);
    }

    private BusinessException versionConflict() {
        return new BusinessException(
                BusinessCode.COMMON_VERSION_CONFLICT, "协议草稿已经发生变化，请刷新后重试");
    }

    private BusinessException publishNotAllowed(String message) {
        return new BusinessException(BusinessCode.LEGAL_DOCUMENT_PUBLISH_NOT_ALLOWED, message);
    }
}
