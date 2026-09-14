package com.dongclaw.backend.module.ai.service.billing;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.ai.model.connection.AiConfigurationStatus;
import com.dongclaw.backend.module.ai.model.request.billing.PointBillingRuleCreateRequest;
import com.dongclaw.backend.module.ai.model.response.billing.PointBillingRuleResponse;
import com.dongclaw.backend.module.auth.mapper.AdminAccountMapper;
import com.dongclaw.backend.module.auth.model.enums.AdminStatus;
import com.dongclaw.backend.module.auth.model.record.AdminAccountCreation;
import com.dongclaw.backend.module.auth.model.record.AdminAccountRecord;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class PointBillingRuleIntegrationTest {

    @Autowired
    private AdminAccountMapper adminAccountMapper;
    @Autowired
    private PointBillingRuleService ruleService;

    private final PublicIdGenerator publicIdGenerator = new PublicIdGenerator();

    @Test
    void shouldPublishNewRuleVersionAndDisablePreviousVersion() {
        final AdminPrincipal principal = createAdministrator();
        final PointBillingRuleResponse first = ruleService.create(
                request("TEXT_STANDARD", "10", "2"), principal, "127.0.0.52");

        assertThat(first.status()).isEqualTo(AiConfigurationStatus.DRAFT);
        final PointBillingRuleResponse firstActive = ruleService.publish(
                first.ruleId(), principal, "127.0.0.52");
        assertThat(firstActive.status()).isEqualTo(AiConfigurationStatus.ACTIVE);
        assertThat(firstActive.ruleVersion()).isEqualTo("1");

        final PointBillingRuleResponse second = ruleService.create(
                request("TEXT_STANDARD", "20", "3"), principal, "127.0.0.52");
        final PointBillingRuleResponse secondActive = ruleService.publish(
                second.ruleId(), principal, "127.0.0.52");

        assertThat(secondActive.ruleVersion()).isEqualTo("2");
        assertThat(secondActive.status()).isEqualTo(AiConfigurationStatus.ACTIVE);
        assertThat(ruleService.detail(first.ruleId()).status())
                .isEqualTo(AiConfigurationStatus.DISABLED);
        assertThat(ruleService.requiredActiveByRuleKey("TEXT_STANDARD").publicId())
                .isEqualTo(second.ruleId());
    }

    @Test
    void shouldRejectFailureChargeGreaterThanReservedPoints() {
        final AdminPrincipal principal = createAdministrator();

        assertThatThrownBy(() -> ruleService.create(
                request("TEXT_INVALID", "5", "6"), principal, "127.0.0.52"))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.code())
                                .isEqualTo(BusinessCode.POINT_BILLING_RULE_INVALID));
    }

    private PointBillingRuleCreateRequest request(
            String ruleKey,
            String reservedPoints,
            String failurePoints) {
        return new PointBillingRuleCreateRequest(
                ruleKey,
                "文本标准积分规则",
                "GENERAL_TEXT",
                reservedPoints,
                "2",
                "1000",
                "500",
                null,
                null,
                "100",
                failurePoints);
    }

    private AdminPrincipal createAdministrator() {
        final String publicId = publicIdGenerator.generate();
        final String username = "point-rule-test-" + publicId;
        assertThat(adminAccountMapper.insert(new AdminAccountCreation(
                publicId,
                username,
                "$2a$12$point.billing.rule.integration.hash",
                "积分规则集成测试管理员",
                AdminStatus.ACTIVE))).isEqualTo(1);
        final AdminAccountRecord account = adminAccountMapper.findByUsername(username);
        return new AdminPrincipal(
                account.id(),
                0,
                account.publicId(),
                account.displayName(),
                "point-rule-integration-token",
                OffsetDateTime.now().plusHours(1));
    }
}
