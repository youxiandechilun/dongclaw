package com.dongclaw.backend.module.payment.service.invoice;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.service.AdminOperationLogService;
import com.dongclaw.backend.module.payment.mapper.invoice.InvoiceConfigurationMapper;
import com.dongclaw.backend.module.payment.model.invoice.InvoiceConfigurationModels;
import com.dongclaw.backend.module.security.model.enums.SecurityCredentialPurpose;
import com.dongclaw.backend.module.security.service.SecurityCredentialService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.time.OffsetDateTime;
import java.time.ZoneId;

@Service
public class InvoiceConfigurationService {

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    private final InvoiceConfigurationMapper mapper;
    private final SecurityCredentialService credentialService;
    private final AdminOperationLogService logService;
    private final PublicIdGenerator idGenerator;

    public InvoiceConfigurationService(
            InvoiceConfigurationMapper mapper,
            SecurityCredentialService credentialService,
            AdminOperationLogService logService,
            PublicIdGenerator idGenerator) {
        this.mapper = mapper;
        this.credentialService = credentialService;
        this.logService = logService;
        this.idGenerator = idGenerator;
    }

    public PageResult<InvoiceConfigurationModels.Response> page(PageQuery query) {
        final long total = mapper.count();
        return total == 0
                ? PageResult.empty(query.pageNo(), query.pageSize())
                : PageResult.of(
                        mapper.page(query.pageSize(), query.offset()).stream()
                                .map(this::response)
                                .toList(),
                        query.pageNo(), query.pageSize(), total);
    }

    @Transactional
    public InvoiceConfigurationModels.Response create(
            InvoiceConfigurationModels.Create request,
            AdminPrincipal principal,
            String ipAddress) {
        validateStructure(
                request.mode(), request.providerName(),
                request.providerApiUri(), request.credentialId());
        final String id = idGenerator.generate();
        if (mapper.insert(
                id, mapper.maxVersion() + 1, request, principal.administratorId()) != 1) {
            throw new IllegalStateException("开票配置写入异常");
        }
        record(principal, AdminOperationEventType.INVOICE_CONFIGURATION_CREATED, id, ipAddress);
        return response(required(id));
    }

    @Transactional
    public InvoiceConfigurationModels.Response update(
            String id,
            InvoiceConfigurationModels.Update request,
            AdminPrincipal principal,
            String ipAddress) {
        final InvoiceConfigurationModels.Record current = required(id);
        if (current.status() != InvoiceConfigurationModels.Status.DRAFT
                && current.status() != InvoiceConfigurationModels.Status.ERROR) {
            throw statusConflict();
        }
        validateStructure(
                request.mode(), request.providerName(),
                request.providerApiUri(), request.credentialId());
        if (mapper.update(current.id(), parse(request.version()), request) != 1) {
            throw versionConflict();
        }
        record(principal, AdminOperationEventType.INVOICE_CONFIGURATION_UPDATED, id, ipAddress);
        return response(required(id));
    }

    @Transactional(noRollbackFor = BusinessException.class)
    public InvoiceConfigurationModels.Response validate(
            String id,
            AdminPrincipal principal,
            String ipAddress) {
        final InvoiceConfigurationModels.Record current = required(id);
        if (current.status() != InvoiceConfigurationModels.Status.DRAFT
                && current.status() != InvoiceConfigurationModels.Status.ERROR) {
            throw statusConflict();
        }
        final OffsetDateTime now = OffsetDateTime.now(ZONE);
        if (current.mode() == InvoiceConfigurationModels.Mode.ELECTRONIC) {
            mapper.validation(
                    current.id(), InvoiceConfigurationModels.Status.ERROR,
                    "ELECTRONIC_INVOICE_PROVIDER_NOT_CONNECTED",
                    "尚未接入可执行真实连通校验的电子发票供应商", now);
            throw new BusinessException(BusinessCode.SYSTEM_DEPENDENCY_UNAVAILABLE,
                    "电子发票供应商尚未接入，不能伪造校验成功");
        }
        mapper.validation(
                current.id(), InvoiceConfigurationModels.Status.READY,
                "MANUAL_INVOICE_STRUCTURE_VALID", "人工开票企业资料结构校验通过", now);
        record(principal, AdminOperationEventType.INVOICE_CONFIGURATION_VALIDATED, id, ipAddress);
        return response(required(id));
    }

    @Transactional
    public InvoiceConfigurationModels.Response publish(
            String id,
            AdminPrincipal principal,
            String ipAddress) {
        final InvoiceConfigurationModels.Record current = required(id);
        if (current.status() != InvoiceConfigurationModels.Status.READY) {
            throw statusConflict();
        }
        mapper.supersede();
        if (mapper.publish(
                current.id(), current.version(), OffsetDateTime.now(ZONE)) != 1) {
            throw versionConflict();
        }
        record(principal, AdminOperationEventType.INVOICE_CONFIGURATION_PUBLISHED, id, ipAddress);
        return response(required(id));
    }

    private void validateStructure(
            InvoiceConfigurationModels.Mode mode,
            String provider,
            String uri,
            String credential) {
        if (mode == InvoiceConfigurationModels.Mode.ELECTRONIC) {
            if (blank(provider) || blank(uri) || blank(credential)) {
                throw invalid("电子发票配置必须提供供应商、HTTPS 地址和安全凭据");
            }
            try {
                if (!"https".equalsIgnoreCase(URI.create(uri).getScheme())) {
                    throw invalid("电子发票供应商地址必须使用 HTTPS");
                }
            } catch (IllegalArgumentException exception) {
                throw invalid("电子发票供应商地址格式错误");
            }
            credentialService.validateActiveReference(
                    credential,
                    SecurityCredentialPurpose.ELECTRONIC_INVOICE_PROVIDER_SECRET);
        }
    }

    private InvoiceConfigurationModels.Record required(String id) {
        final InvoiceConfigurationModels.Record value = mapper.find(id);
        if (value == null) {
            throw new BusinessException(
                    BusinessCode.INVOICE_CONFIGURATION_NOT_FOUND, "开票配置不存在");
        }
        return value;
    }
    private InvoiceConfigurationModels.Response response(
            InvoiceConfigurationModels.Record value) {
        return new InvoiceConfigurationModels.Response(
                value.publicId(), Long.toString(value.configurationVersion()),
                value.mode(), value.status(), value.enterpriseName(),
                maskTax(value.taxpayerNumber()), maskEmail(value.contactEmail()),
                value.providerName(), value.providerApiUri(), value.credentialPublicId(),
                value.lastValidationCode(), value.lastValidationMessage(),
                value.lastValidatedAt(), value.publishedAt(), Long.toString(value.version()),
                value.createdAt(), value.updatedAt());
    }

    private String maskTax(String value) {
        return value.length() <= 6
                ? "******"
                : value.substring(0, 3) + "***" + value.substring(value.length() - 3);
    }

    private String maskEmail(String value) {
        final int separator = value.indexOf('@');
        return separator < 1 ? "***" : value.charAt(0) + "***" + value.substring(separator);
    }

    private boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private long parse(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException exception) {
            throw versionConflict();
        }
    }

    private BusinessException invalid(String message) {
        return new BusinessException(BusinessCode.INVOICE_CONFIGURATION_INVALID, message);
    }

    private BusinessException statusConflict() {
        return new BusinessException(
                BusinessCode.INVOICE_CONFIGURATION_STATUS_CONFLICT,
                "当前开票配置状态不允许该操作");
    }

    private BusinessException versionConflict() {
        return new BusinessException(
                BusinessCode.COMMON_VERSION_CONFLICT,
                "开票配置已经变化，请刷新后重试");
    }

    private void record(
            AdminPrincipal principal,
            AdminOperationEventType event,
            String id,
            String ipAddress) {
        logService.recordSuccess(
                principal.administratorId(), event,
                AdminResourceType.INVOICE_CONFIGURATION, id, ipAddress);
    }
}
