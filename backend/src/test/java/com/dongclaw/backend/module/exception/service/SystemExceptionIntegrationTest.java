package com.dongclaw.backend.module.exception.service;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.auth.mapper.AdminAccountMapper;
import com.dongclaw.backend.module.auth.model.enums.AdminStatus;
import com.dongclaw.backend.module.auth.model.record.AdminAccountCreation;
import com.dongclaw.backend.module.auth.model.record.AdminAccountRecord;
import com.dongclaw.backend.module.exception.mapper.SystemExceptionMapper;
import com.dongclaw.backend.module.exception.model.ExceptionModels;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class SystemExceptionIntegrationTest {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    @Autowired private AdminAccountMapper adminAccountMapper;
    @Autowired private SystemExceptionMapper exceptionMapper;
    @Autowired private SystemExceptionService exceptionService;

    private final PublicIdGenerator publicIdGenerator = new PublicIdGenerator();

    @Test
    void shouldSynchronizeQueryAndTrackExceptionActions() {
        assertThat(exceptionMapper.detectedCandidates()).isNotNull();
        final AdminPrincipal principal = createAdministrator();
        final String exceptionId = publicIdGenerator.generate();
        final String relatedId = publicIdGenerator.generate();
        final ExceptionModels.Candidate candidate = new ExceptionModels.Candidate(
                ExceptionModels.Type.PAYMENT_CALLBACK_ABNORMAL,
                ExceptionModels.Level.HIGH, "PAYMENT_CALLBACK", relatedId,
                "支付回调验签失败", "核对支付配置和供应商通知",
                "PAYMENT_CALLBACK_INVALID", "test-exception:" + exceptionId,
                OffsetDateTime.now(BUSINESS_ZONE));
        assertThat(exceptionMapper.insertDetected(exceptionId, candidate)).isEqualTo(1);

        assertThat(exceptionService.page(new PageQuery(1, 100, null, null)).items())
                .filteredOn(item -> item.exceptionId().equals(exceptionId))
                .singleElement()
                .satisfies(item -> {
                    assertThat(item.type())
                            .isEqualTo(ExceptionModels.Type.PAYMENT_CALLBACK_ABNORMAL);
                    assertThat(item.status()).isEqualTo(ExceptionModels.Status.OPEN);
                });

        final ExceptionModels.Detail watching = exceptionService.watch(
                exceptionId, new ExceptionModels.ActionRequest("0", "等待供应商侧日志"),
                principal, "127.0.0.91");
        assertThat(watching.status()).isEqualTo(ExceptionModels.Status.WATCHING);
        assertThat(watching.version()).isEqualTo("1");
        assertThat(watching.actions()).singleElement()
                .extracting(ExceptionModels.Action::actionType)
                .isEqualTo(ExceptionModels.ActionType.WATCH);

        final ExceptionModels.Detail resolved = exceptionService.resolve(
                exceptionId, new ExceptionModels.ActionRequest("1", "已核对并完成修复"),
                principal, "127.0.0.91");
        assertThat(resolved.status()).isEqualTo(ExceptionModels.Status.RESOLVED);
        assertThat(resolved.actions()).hasSize(2);
    }

    private AdminPrincipal createAdministrator() {
        final String publicId = publicIdGenerator.generate();
        final String username = "system-exception-" + publicId;
        assertThat(adminAccountMapper.insert(new AdminAccountCreation(
                publicId, username, "$2a$12$system.exception.test.hash",
                "异常中心集成测试管理员", AdminStatus.ACTIVE))).isEqualTo(1);
        final AdminAccountRecord account = adminAccountMapper.findByUsername(username);
        return new AdminPrincipal(
                account.id(), 0, account.publicId(), account.displayName(),
                "system-exception-token", OffsetDateTime.now(BUSINESS_ZONE).plusHours(1));
    }
}
