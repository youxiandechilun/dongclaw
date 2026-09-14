package com.dongclaw.backend.module.security.service;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.service.AdminOperationLogService;
import com.dongclaw.backend.module.security.mapper.SecurityPolicyMapper;
import com.dongclaw.backend.module.security.model.enums.SecurityPolicyStatus;
import com.dongclaw.backend.module.security.model.enums.SecurityPolicyType;
import com.dongclaw.backend.module.security.model.record.SecurityPolicyCreation;
import com.dongclaw.backend.module.security.model.record.SecurityPolicyRecord;
import com.dongclaw.backend.module.security.model.record.SecurityPolicyUpdate;
import com.dongclaw.backend.module.security.model.request.SecurityPolicyCreateRequest;
import com.dongclaw.backend.module.security.model.request.SecurityPolicyUpdateRequest;
import com.dongclaw.backend.module.security.model.response.SecurityPolicyResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class SecurityPolicyService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");
    private static final String VALIDATION_CODE = "SECURITY_POLICY_STRUCTURE_VALID";
    private static final String VALIDATION_MESSAGE = "策略字段和 IP 网段结构校验通过";

    private final SecurityPolicyMapper policyMapper;
    private final AdminOperationLogService operationLogService;
    private final PublicIdGenerator publicIdGenerator;

    public SecurityPolicyService(
            SecurityPolicyMapper policyMapper,
            AdminOperationLogService operationLogService,
            PublicIdGenerator publicIdGenerator) {
        this.policyMapper = policyMapper;
        this.operationLogService = operationLogService;
        this.publicIdGenerator = publicIdGenerator;
    }

    public PageResult<SecurityPolicyResponse> page(PageQuery query) {
        final long total = policyMapper.count();
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        return PageResult.of(
                policyMapper.page(query).stream().map(this::response).toList(),
                query.pageNo(), query.pageSize(), total);
    }

    @Transactional
    public SecurityPolicyResponse create(
            SecurityPolicyCreateRequest request,
            AdminPrincipal principal,
            String ipAddress) {
        final List<String> ranges = validate(
                request.type(), request.windowSeconds(), request.maxAttempts(),
                request.lockSeconds(), request.amountThresholdFen(), request.requireMfa(),
                request.retentionDays(), request.ipCidrs());
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        final String publicId = publicIdGenerator.generate();
        final SecurityPolicyCreation creation = new SecurityPolicyCreation(
                publicId, request.policyKey(),
                policyMapper.maxVersionForUpdate(request.policyKey()) + 1,
                request.type(), request.riskLevel(), request.subject().strip(),
                SecurityPolicyStatus.DRAFT, request.windowSeconds(), request.maxAttempts(),
                request.lockSeconds(), request.amountThresholdFen(), request.requireMfa(),
                request.retentionDays(), VALIDATION_CODE, VALIDATION_MESSAGE,
                now, principal.administratorId());
        if (policyMapper.insert(creation) != 1) {
            throw new IllegalStateException("安全策略草稿写入异常");
        }
        final SecurityPolicyRecord created = required(publicId);
        replaceRanges(created.id(), ranges);
        record(principal, AdminOperationEventType.SECURITY_POLICY_CREATED, publicId, ipAddress);
        return response(required(publicId));
    }

    @Transactional
    public SecurityPolicyResponse update(
            String policyId,
            SecurityPolicyUpdateRequest request,
            AdminPrincipal principal,
            String ipAddress) {
        final SecurityPolicyRecord current = required(policyId);
        requireDraft(current);
        final List<String> ranges = validate(
                current.policyType(), request.windowSeconds(), request.maxAttempts(),
                request.lockSeconds(), request.amountThresholdFen(), request.requireMfa(),
                request.retentionDays(), request.ipCidrs());
        final SecurityPolicyUpdate update = new SecurityPolicyUpdate(
                current.id(), request.riskLevel(), request.subject().strip(),
                request.windowSeconds(), request.maxAttempts(), request.lockSeconds(),
                request.amountThresholdFen(), request.requireMfa(), request.retentionDays(),
                VALIDATION_CODE, VALIDATION_MESSAGE, OffsetDateTime.now(BUSINESS_ZONE),
                parseVersion(request.version()));
        if (policyMapper.updateDraft(update) != 1) {
            throw versionConflict();
        }
        replaceRanges(current.id(), ranges);
        record(principal, AdminOperationEventType.SECURITY_POLICY_UPDATED, policyId, ipAddress);
        return response(required(policyId));
    }

    @Transactional
    public SecurityPolicyResponse publish(
            String policyId,
            AdminPrincipal principal,
            String ipAddress) {
        final SecurityPolicyRecord current = required(policyId);
        requireDraft(current);
        if (!VALIDATION_CODE.equals(current.validationCode())) {
            throw invalid("安全策略尚未通过结构校验");
        }
        policyMapper.supersedePublished(current.policyKey(), current.id());
        if (policyMapper.publish(
                current.id(), current.version(), OffsetDateTime.now(BUSINESS_ZONE)) != 1) {
            throw versionConflict();
        }
        record(principal, AdminOperationEventType.SECURITY_POLICY_PUBLISHED, policyId, ipAddress);
        return response(required(policyId));
    }

    private List<String> validate(
            SecurityPolicyType type,
            Integer windowSeconds,
            Integer maxAttempts,
            Integer lockSeconds,
            Long amountThresholdFen,
            Boolean requireMfa,
            Integer retentionDays,
            List<String> ranges) {
        switch (type) {
            case ADMIN_IP_ACCESS -> require(!ranges.isEmpty(), "管理员 IP 策略至少需要一个 CIDR 网段");
            case ADMIN_AUTHENTICATION -> require(requireMfa != null, "管理员认证策略必须声明双重验证要求");
            case STEP_UP_AUTHENTICATION -> require(windowSeconds != null, "高风险操作策略必须声明再次验证有效时间");
            case USER_LOGIN_RATE_LIMIT, VERIFICATION_RATE_LIMIT, TEMPORARY_RESTRICTION ->
                    require(windowSeconds != null && maxAttempts != null && lockSeconds != null,
                            "频率或临时限制策略必须声明窗口、次数和限制时长");
            case PAYMENT_RISK, REFUND_RISK ->
                    require(amountThresholdFen != null, "支付或退款策略必须声明金额阈值");
            case EVENT_RETENTION -> require(retentionDays != null, "事件保留策略必须声明保留天数");
        }
        final Set<String> normalized = new HashSet<>();
        for (String range : ranges) {
            final String value = range.strip();
            validateCidr(value);
            if (!normalized.add(value)) {
                throw invalid("安全策略包含重复 IP 网段");
            }
        }
        return normalized.stream().sorted().toList();
    }

    private void validateCidr(String value) {
        final int separator = value.lastIndexOf('/');
        if (separator <= 0 || separator == value.length() - 1) {
            throw invalid("IP 网段必须使用 CIDR 格式");
        }
        final String addressText = value.substring(0, separator);
        final int prefix;
        try {
            prefix = Integer.parseInt(value.substring(separator + 1));
            final InetAddress address = InetAddress.getByName(addressText);
            final boolean ipv6 = address instanceof Inet6Address;
            if ((ipv6 && prefix > 128) || (!ipv6 && prefix > 32) || prefix < 0) {
                throw invalid("IP 网段前缀长度无效");
            }
            if (!ipv6 && !validIpv4Literal(addressText)) {
                throw invalid("IPv4 网段地址无效");
            }
        } catch (NumberFormatException | UnknownHostException exception) {
            throw invalid("IP 网段格式无效");
        }
    }

    private boolean validIpv4Literal(String address) {
        final String[] parts = address.split("\\.", -1);
        if (parts.length != 4) {
            return false;
        }
        for (String part : parts) {
            try {
                if (part.isEmpty() || Integer.parseInt(part) > 255) {
                    return false;
                }
            } catch (NumberFormatException exception) {
                return false;
            }
        }
        return true;
    }

    private void replaceRanges(long policyId, List<String> ranges) {
        policyMapper.deleteIpRanges(policyId);
        for (String range : ranges) {
            if (policyMapper.insertIpRange(policyId, range) != 1) {
                throw new IllegalStateException("安全策略 IP 网段写入异常");
            }
        }
    }

    private SecurityPolicyResponse response(SecurityPolicyRecord policy) {
        return new SecurityPolicyResponse(
                policy.publicId(), policy.policyType(), policy.riskLevel(), policy.subject(),
                Long.toString(policy.policyVersion()), policy.createdAt(), policy.status(),
                policy.lastValidatedAt(), policy.policyKey(), policy.windowSeconds(),
                policy.maxAttempts(), policy.lockSeconds(), policy.amountThresholdFen(),
                policy.requireMfa(), policy.retentionDays(), policyMapper.ipRanges(policy.id()),
                policy.validationCode(), policy.validationMessage(), policy.publishedAt(),
                Long.toString(policy.version()), policy.updatedAt());
    }

    private SecurityPolicyRecord required(String publicId) {
        final SecurityPolicyRecord policy = policyMapper.findByPublicId(publicId);
        if (policy == null) {
            throw new BusinessException(BusinessCode.SECURITY_POLICY_NOT_FOUND, "安全策略不存在");
        }
        return policy;
    }

    private void requireDraft(SecurityPolicyRecord policy) {
        if (policy.status() != SecurityPolicyStatus.DRAFT) {
            throw new BusinessException(
                    BusinessCode.SECURITY_POLICY_STATUS_CONFLICT,
                    "只有草稿状态的安全策略可以修改或发布");
        }
    }

    private long parseVersion(String version) {
        try {
            return Long.parseLong(version);
        } catch (NumberFormatException exception) {
            throw versionConflict();
        }
    }

    private void require(boolean condition, String message) {
        if (!condition) {
            throw invalid(message);
        }
    }

    private void record(
            AdminPrincipal principal, AdminOperationEventType event,
            String publicId, String ipAddress) {
        operationLogService.recordSuccess(
                principal.administratorId(), event,
                AdminResourceType.SECURITY_POLICY, publicId, ipAddress);
    }

    private BusinessException invalid(String message) {
        return new BusinessException(BusinessCode.SECURITY_POLICY_INVALID, message);
    }

    private BusinessException versionConflict() {
        return new BusinessException(
                BusinessCode.COMMON_VERSION_CONFLICT,
                "安全策略已经变化，请刷新后重试");
    }
}
