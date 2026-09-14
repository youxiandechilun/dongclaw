package com.dongclaw.backend.module.security.service;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.auth.mapper.AdminAccountMapper;
import com.dongclaw.backend.module.auth.model.enums.AdminStatus;
import com.dongclaw.backend.module.auth.model.record.AdminAccountCreation;
import com.dongclaw.backend.module.auth.model.record.AdminAccountRecord;
import com.dongclaw.backend.module.security.mapper.SecurityEventMapper;
import com.dongclaw.backend.module.security.model.enums.SecurityEventEnums.AuthenticationMethod;
import com.dongclaw.backend.module.security.model.enums.SecurityEventEnums.LoginOutcome;
import com.dongclaw.backend.module.security.model.enums.SecurityEventEnums.PrincipalType;
import com.dongclaw.backend.module.security.model.enums.SecurityEventEnums.RiskEventStatus;
import com.dongclaw.backend.module.security.model.enums.SecurityEventEnums.RiskEventType;
import com.dongclaw.backend.module.security.model.enums.SecurityPolicyStatus;
import com.dongclaw.backend.module.security.model.enums.SecurityPolicyType;
import com.dongclaw.backend.module.security.model.enums.SecurityRiskLevel;
import com.dongclaw.backend.module.security.model.record.event.SecurityLoginEventCreation;
import com.dongclaw.backend.module.security.model.record.event.SecurityRiskEventCreation;
import com.dongclaw.backend.module.security.model.request.SecurityPolicyCreateRequest;
import com.dongclaw.backend.module.security.model.request.SecurityPolicyUpdateRequest;
import com.dongclaw.backend.module.security.model.response.SecurityPolicyResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class SecurityPolicyIntegrationTest {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    @Autowired private AdminAccountMapper adminAccountMapper;
    @Autowired private SecurityEventMapper eventMapper;
    @Autowired private SecurityPolicyService policyService;
    @Autowired private SecurityEventService eventService;

    private final PublicIdGenerator publicIdGenerator = new PublicIdGenerator();

    @Test
    void shouldVersionUpdatePublishAndSupersedeSecurityPolicies() {
        final AdminPrincipal principal = createAdministrator();
        final String policyKey = "ADMIN_IP_" + principal.administratorPublicId();
        final SecurityPolicyResponse first = policyService.create(
                createRequest(policyKey, List.of("10.10.0.0/16")),
                principal, "127.0.0.81");
        assertThat(first.policyVersion()).isEqualTo("1");
        assertThat(first.status()).isEqualTo(SecurityPolicyStatus.DRAFT);
        assertThat(first.ipCidrs()).containsExactly("10.10.0.0/16");

        final SecurityPolicyResponse updated = policyService.update(
                first.recordId(), new SecurityPolicyUpdateRequest(
                        SecurityRiskLevel.CRITICAL, "管理员后台来源网段",
                        null, null, null, null, null, null,
                        List.of("10.10.0.0/16", "2001:db8::/32"), first.version()),
                principal, "127.0.0.81");
        assertThat(updated.version()).isEqualTo("1");
        assertThat(updated.ipCidrs()).containsExactly("10.10.0.0/16", "2001:db8::/32");

        assertThatThrownBy(() -> policyService.update(
                first.recordId(), new SecurityPolicyUpdateRequest(
                        SecurityRiskLevel.HIGH, "过期修改",
                        null, null, null, null, null, null,
                        List.of("10.0.0.0/8"), "0"),
                principal, "127.0.0.81"))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.code())
                                .isEqualTo(BusinessCode.COMMON_VERSION_CONFLICT));

        final SecurityPolicyResponse published = policyService.publish(
                first.recordId(), principal, "127.0.0.81");
        assertThat(published.status()).isEqualTo(SecurityPolicyStatus.PUBLISHED);

        final SecurityPolicyResponse second = policyService.create(
                createRequest(policyKey, List.of("10.20.0.0/16")),
                principal, "127.0.0.81");
        assertThat(second.policyVersion()).isEqualTo("2");
        assertThat(policyService.publish(second.recordId(), principal, "127.0.0.81").status())
                .isEqualTo(SecurityPolicyStatus.PUBLISHED);

        final List<SecurityPolicyResponse> policies = policyService.page(
                new PageQuery(1, 100, null, null)).items().stream()
                .filter(item -> item.policyKey().equals(policyKey)).toList();
        assertThat(policies).hasSize(2);
        assertThat(policies)
                .filteredOn(item -> item.recordId().equals(first.recordId()))
                .singleElement().extracting(SecurityPolicyResponse::status)
                .isEqualTo(SecurityPolicyStatus.SUPERSEDED);
    }

    @Test
    void shouldRejectInvalidCidrAndMapPersistedSecurityEvents() {
        final AdminPrincipal principal = createAdministrator();
        assertThatThrownBy(() -> policyService.create(
                createRequest("INVALID_CIDR_" + principal.administratorPublicId(),
                        List.of("10.0.0.999/24")),
                principal, "127.0.0.82"))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.code())
                                .isEqualTo(BusinessCode.SECURITY_POLICY_INVALID));

        final String loginId = publicIdGenerator.generate();
        final String riskId = publicIdGenerator.generate();
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        assertThat(eventMapper.insertLoginEvent(new SecurityLoginEventCreation(
                loginId, PrincipalType.ADMINISTRATOR, principal.administratorPublicId(),
                AuthenticationMethod.ADMIN_PASSWORD, LoginOutcome.SUCCESS,
                BusinessCode.COMMON_SUCCESS, "127.0.*.*", "a".repeat(64),
                "security-event-test", now))).isEqualTo(1);
        assertThat(eventMapper.insertRiskEvent(new SecurityRiskEventCreation(
                riskId, RiskEventType.ADMIN_IP_RATE_LIMIT, SecurityRiskLevel.HIGH,
                "IP", "127.0.*.*", BusinessCode.SYSTEM_RATE_LIMITED,
                null, RiskEventStatus.OPEN, now))).isEqualTo(1);

        assertThat(eventService.loginEvents(new PageQuery(1, 100, null, null)).items())
                .filteredOn(item -> item.recordId().equals(loginId))
                .singleElement()
                .satisfies(item -> {
                    assertThat(item.principalType()).isEqualTo(PrincipalType.ADMINISTRATOR);
                    assertThat(item.outcome()).isEqualTo(LoginOutcome.SUCCESS);
                    assertThat(item.ipAddressMasked()).isEqualTo("127.0.*.*");
                });
        assertThat(eventService.riskEvents(new PageQuery(1, 100, null, null)).items())
                .filteredOn(item -> item.recordId().equals(riskId))
                .singleElement()
                .satisfies(item -> {
                    assertThat(item.type()).isEqualTo(RiskEventType.ADMIN_IP_RATE_LIMIT);
                    assertThat(item.status()).isEqualTo(RiskEventStatus.OPEN);
                    assertThat(item.version()).isEqualTo("0");
                });
    }

    private SecurityPolicyCreateRequest createRequest(String key, List<String> ranges) {
        return new SecurityPolicyCreateRequest(
                key, SecurityPolicyType.ADMIN_IP_ACCESS, SecurityRiskLevel.HIGH,
                "管理员后台来源网段", null, null, null, null, null, null, ranges);
    }

    private AdminPrincipal createAdministrator() {
        final String publicId = publicIdGenerator.generate();
        final String username = "security-policy-" + publicId;
        assertThat(adminAccountMapper.insert(new AdminAccountCreation(
                publicId, username, "$2a$12$security.policy.test.hash",
                "安全策略集成测试管理员", AdminStatus.ACTIVE))).isEqualTo(1);
        final AdminAccountRecord account = adminAccountMapper.findByUsername(username);
        return new AdminPrincipal(
                account.id(), 0, account.publicId(), account.displayName(),
                "security-policy-token", OffsetDateTime.now(BUSINESS_ZONE).plusHours(1));
    }
}
