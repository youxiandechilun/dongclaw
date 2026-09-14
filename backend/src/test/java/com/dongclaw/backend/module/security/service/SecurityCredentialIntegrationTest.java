package com.dongclaw.backend.module.security.service;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.auth.mapper.AdminAccountMapper;
import com.dongclaw.backend.module.auth.model.enums.AdminStatus;
import com.dongclaw.backend.module.auth.model.record.AdminAccountCreation;
import com.dongclaw.backend.module.auth.model.record.AdminAccountRecord;
import com.dongclaw.backend.module.security.mapper.SecurityCredentialMapper;
import com.dongclaw.backend.module.security.model.enums.SecurityCredentialPurpose;
import com.dongclaw.backend.module.security.model.enums.SecurityCredentialStatus;
import com.dongclaw.backend.module.security.model.record.SecurityCredentialRecord;
import com.dongclaw.backend.module.security.model.request.SecurityCredentialCreateRequest;
import com.dongclaw.backend.module.security.model.request.SecurityCredentialPageQuery;
import com.dongclaw.backend.module.security.model.request.SecurityCredentialRotateRequest;
import com.dongclaw.backend.module.security.model.response.SecurityCredentialResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties =
        "DONGCLAW_CREDENTIAL_MASTER_KEY=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=")
@Transactional
class SecurityCredentialIntegrationTest {

    @Autowired
    private AdminAccountMapper adminAccountMapper;
    @Autowired
    private SecurityCredentialMapper securityCredentialMapper;
    @Autowired
    private SecurityCredentialService securityCredentialService;

    private final PublicIdGenerator publicIdGenerator = new PublicIdGenerator();

    @Test
    void shouldPersistEncryptedCredentialAndRotateWithoutReadingPlaintext() {
        final AdminPrincipal principal = createAdministrator();
        final SecurityCredentialResponse created = securityCredentialService.create(
                new SecurityCredentialCreateRequest(
                        SecurityCredentialPurpose.MESSAGE_PROVIDER_SECRET,
                        "first-provider-secret",
                        OffsetDateTime.now().plusDays(30)),
                principal,
                "127.0.0.41");

        assertThat(created.status()).isEqualTo(SecurityCredentialStatus.ACTIVE);
        assertThat(created.maskedSummary()).isEqualTo("****cret");
        final SecurityCredentialRecord stored = securityCredentialMapper.findByPublicId(created.credentialId());
        assertThat(new String(stored.encryptedValue(), StandardCharsets.UTF_8))
                .doesNotContain("first-provider-secret");
        final char[] resolved = securityCredentialService.resolveActive(
                created.credentialId(),
                SecurityCredentialPurpose.MESSAGE_PROVIDER_SECRET);
        assertThat(resolved).containsExactly("first-provider-secret".toCharArray());
        Arrays.fill(resolved, '\0');

        final SecurityCredentialResponse replacement = securityCredentialService.rotate(
                created.credentialId(),
                new SecurityCredentialRotateRequest(
                        "second-provider-secret",
                        "供应商密钥定期轮换",
                        OffsetDateTime.now().plusDays(60)),
                principal,
                "127.0.0.41");
        assertThat(replacement.credentialId()).isNotEqualTo(created.credentialId());
        assertThat(securityCredentialMapper.findByPublicId(created.credentialId()).status())
                .isEqualTo(SecurityCredentialStatus.ROTATED);
        assertThat(securityCredentialService.page(new SecurityCredentialPageQuery(
                1, 20, SecurityCredentialPurpose.MESSAGE_PROVIDER_SECRET,
                null, null, null)).items()).hasSize(2);

        assertThatThrownBy(() -> securityCredentialService.resolveActive(
                created.credentialId(),
                SecurityCredentialPurpose.MESSAGE_PROVIDER_SECRET))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.code())
                                .isEqualTo(BusinessCode.SECURITY_CREDENTIAL_STATUS_CONFLICT));
    }

    private AdminPrincipal createAdministrator() {
        final String publicId = publicIdGenerator.generate();
        final String username = "credential-test-" + publicId;
        assertThat(adminAccountMapper.insert(new AdminAccountCreation(
                publicId,
                username,
                "$2a$12$security.credential.test.hash",
                "安全凭据集成测试管理员",
                AdminStatus.ACTIVE))).isEqualTo(1);
        final AdminAccountRecord account = adminAccountMapper.findByUsername(username);
        return new AdminPrincipal(
                account.id(),
                0,
                account.publicId(),
                account.displayName(),
                "integration-access-token",
                OffsetDateTime.now().plusHours(1));
    }
}
