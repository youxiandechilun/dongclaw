package com.dongclaw.backend.module.payment.service;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.auth.mapper.AdminAccountMapper;
import com.dongclaw.backend.module.auth.model.enums.AdminStatus;
import com.dongclaw.backend.module.auth.model.record.AdminAccountCreation;
import com.dongclaw.backend.module.auth.model.record.AdminAccountRecord;
import com.dongclaw.backend.module.payment.model.invoice.InvoiceConfigurationModels;
import com.dongclaw.backend.module.payment.service.invoice.InvoiceConfigurationService;
import com.dongclaw.backend.module.point.mapper.PointAccountMapper;
import com.dongclaw.backend.module.point.model.GiftRuleModels;
import com.dongclaw.backend.module.point.service.GiftRuleService;
import com.dongclaw.backend.module.point.service.RegistrationGiftService;
import com.dongclaw.backend.module.security.model.enums.SecurityCredentialPurpose;
import com.dongclaw.backend.module.security.model.request.SecurityCredentialCreateRequest;
import com.dongclaw.backend.module.security.service.SecurityCredentialService;
import com.dongclaw.backend.module.user.model.enums.UserStatus;
import com.dongclaw.backend.module.userauth.mapper.UserAccountMapper;
import com.dongclaw.backend.module.userauth.model.account.PhoneUserCreation;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties =
        "DONGCLAW_CREDENTIAL_MASTER_KEY=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=")
@Transactional
class BillingConfigurationIntegrationTest {

    @Autowired
    private AdminAccountMapper adminMapper;
    @Autowired
    private UserAccountMapper userMapper;
    @Autowired
    private PointAccountMapper pointMapper;
    @Autowired
    private GiftRuleService giftService;
    @Autowired
    private RegistrationGiftService registrationGiftService;
    @Autowired
    private InvoiceConfigurationService invoiceService;
    @Autowired
    private SecurityCredentialService credentialService;

    private final PublicIdGenerator ids = new PublicIdGenerator();

    @Test
    void shouldPublishRegistrationGiftAndManualInvoiceConfiguration() {
        final AdminPrincipal admin = createAdmin();
        final var gift = giftService.create(new GiftRuleModels.Create(
                "REGISTRATION_" + admin.administratorPublicId(),
                GiftRuleModels.Type.REGISTRATION,
                "新用户注册赠送", 88L, null, null, 1), admin, "127.0.0.101");
        assertThat(giftService.publish(gift.ruleId(), admin, "127.0.0.101").status())
                .isEqualTo(GiftRuleModels.Status.PUBLISHED);
        final String userId = ids.generate();
        assertThat(userMapper.insertPhoneUser(new PhoneUserCreation(
                userId, "16" + userId.substring(0, 24), UserStatus.ACTIVE))).isEqualTo(1);
        final var user = userMapper.findByPhone("16" + userId.substring(0, 24));
        registrationGiftService.initialize(user.id(), user.publicId());
        assertThat(pointMapper.findByUserIdForUpdate(user.id()).availablePoints()).isEqualTo(88);

        final var invoice = invoiceService.create(new InvoiceConfigurationModels.Create(
                InvoiceConfigurationModels.Mode.MANUAL,
                "东爪测试企业", "91310000TEST001", "finance@example.com",
                null, null, null), admin, "127.0.0.101");
        final var ready = invoiceService.validate(
                invoice.configId(), admin, "127.0.0.101");
        assertThat(ready.status()).isEqualTo(InvoiceConfigurationModels.Status.READY);
        assertThat(invoiceService.publish(
                invoice.configId(), admin, "127.0.0.101").status())
                .isEqualTo(InvoiceConfigurationModels.Status.PUBLISHED);
    }

    @Test
    void shouldPersistElectronicProviderFailureEvidence() {
        final AdminPrincipal admin = createAdmin();
        final String credentialId = credentialService.create(
                new SecurityCredentialCreateRequest(
                        SecurityCredentialPurpose.ELECTRONIC_INVOICE_PROVIDER_SECRET,
                        "electronic-invoice-provider-test-secret",
                        OffsetDateTime.now().plusDays(30)),
                admin, "127.0.0.102").credentialId();
        final var electronic = invoiceService.create(
                new InvoiceConfigurationModels.Create(
                        InvoiceConfigurationModels.Mode.ELECTRONIC,
                        "东爪电子发票测试企业", "91310000TEST002",
                        "invoice@example.com", "未接入供应商",
                        "https://invoice-provider.example.test/api", credentialId),
                admin, "127.0.0.102");

        assertThatThrownBy(() -> invoiceService.validate(
                electronic.configId(), admin, "127.0.0.102"))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.code())
                                .isEqualTo(BusinessCode.SYSTEM_DEPENDENCY_UNAVAILABLE));

        assertThat(invoiceService.page(new PageQuery(1, 100, null, null)).items())
                .filteredOn(item -> item.configId().equals(electronic.configId()))
                .singleElement()
                .satisfies(item -> {
                    assertThat(item.status()).isEqualTo(InvoiceConfigurationModels.Status.ERROR);
                    assertThat(item.lastValidationCode())
                            .isEqualTo("ELECTRONIC_INVOICE_PROVIDER_NOT_CONNECTED");
                });
    }

    private AdminPrincipal createAdmin() {
        final String id = ids.generate();
        final String username = "billing-config-" + id;
        assertThat(adminMapper.insert(new AdminAccountCreation(
                id, username, "$2a$12$billing.configuration.hash",
                "账务配置测试管理员", AdminStatus.ACTIVE))).isEqualTo(1);
        final AdminAccountRecord account = adminMapper.findByUsername(username);
        return new AdminPrincipal(
                account.id(), 0, account.publicId(), account.displayName(),
                "token", OffsetDateTime.now().plusHours(1));
    }
}
