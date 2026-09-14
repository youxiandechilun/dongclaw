package com.dongclaw.backend.module.supportrequest.service;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.common.web.UserPrincipal;
import com.dongclaw.backend.module.auth.mapper.AdminAccountMapper;
import com.dongclaw.backend.module.auth.model.enums.AdminStatus;
import com.dongclaw.backend.module.auth.model.record.AdminAccountCreation;
import com.dongclaw.backend.module.auth.model.record.AdminAccountRecord;
import com.dongclaw.backend.module.supportrequest.model.ServiceRequestEnums;
import com.dongclaw.backend.module.supportrequest.model.ServiceRequestRequests;
import com.dongclaw.backend.module.user.model.enums.UserStatus;
import com.dongclaw.backend.module.userauth.mapper.UserAccountMapper;
import com.dongclaw.backend.module.userauth.model.account.PhoneUserCreation;
import com.dongclaw.backend.module.userauth.model.account.UserAuthenticationRecord;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class UserServiceRequestIntegrationTest {

    @Autowired private UserServiceRequestService requestService;
    @Autowired private UserAccountMapper userAccountMapper;
    @Autowired private AdminAccountMapper adminAccountMapper;

    private final PublicIdGenerator publicIdGenerator = new PublicIdGenerator();

    @Test
    void shouldCreateProcessAndResolveCancellationRequest() {
        final UserPrincipal user = createUser();
        final AdminPrincipal administrator = createAdministrator();

        final var created = requestService.requestCancellation(
                user, new ServiceRequestRequests.Cancellation("不再使用服务"),
                "cancel-idempotency-key");
        assertThat(created.status()).isEqualTo(ServiceRequestEnums.Status.SUBMITTED);
        assertThat(requestService.requestCancellation(
                user, new ServiceRequestRequests.Cancellation("不再使用服务"),
                "cancel-idempotency-key").requestId()).isEqualTo(created.requestId());
        assertThatThrownBy(() -> requestService.requestCancellation(
                user, new ServiceRequestRequests.Cancellation("不同的申请原因"),
                "cancel-idempotency-key"))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.code())
                                .isEqualTo(BusinessCode.COMMON_IDEMPOTENCY_CONFLICT));

        final var accepted = requestService.accept(
                created.requestId(), administrator, "127.0.0.93");
        assertThat(accepted.status()).isEqualTo(ServiceRequestEnums.Status.ACCEPTED);
        assertThat(accepted.processingRecords()).singleElement()
                .extracting(item -> item.type())
                .isEqualTo(ServiceRequestEnums.RecordType.ACCEPTED);

        final var processing = requestService.addProcessingRecord(
                created.requestId(), new ServiceRequestRequests.ProcessingRecord(
                        "已核对账户与未完成业务", accepted.lockVersion()),
                administrator, "127.0.0.93");
        assertThat(processing.status()).isEqualTo(ServiceRequestEnums.Status.PROCESSING);
        assertThat(processing.processingRecords()).hasSize(2);

        final var resolved = requestService.resolve(
                created.requestId(), new ServiceRequestRequests.Resolve(
                        ServiceRequestEnums.Resolution.RESOLVED,
                        "身份与业务状态核验完成，账号已关闭",
                        processing.lockVersion()),
                administrator, "127.0.0.93");
        assertThat(resolved.status()).isEqualTo(ServiceRequestEnums.Status.RESOLVED);
        assertThat(resolved.processingRecords()).hasSize(3);
        assertThat(resolved.resolutionSummary()).contains("账号已关闭");

        final UserAuthenticationRecord closed = userAccountMapper.findById(user.userId());
        assertThat(closed.status()).isEqualTo(UserStatus.CLOSED);
        assertThat(closed.phone()).isNull();
        assertThat(requestService.page(new PageQuery(1, 20, null, null)).items())
                .anySatisfy(item -> assertThat(item.requestId()).isEqualTo(created.requestId()));
    }

    private UserPrincipal createUser() {
        final String publicId = publicIdGenerator.generate();
        final String phone = "138" + String.format("%08d", Math.floorMod(
                System.nanoTime(), 100_000_000L));
        assertThat(userAccountMapper.insertPhoneUser(new PhoneUserCreation(
                publicId, phone, UserStatus.ACTIVE))).isEqualTo(1);
        final UserAuthenticationRecord user = userAccountMapper.findByPhone(phone);
        return new UserPrincipal(
                user.id(), 0, user.publicId(), "support-user-session",
                OffsetDateTime.now().plusHours(1));
    }

    private AdminPrincipal createAdministrator() {
        final String publicId = publicIdGenerator.generate();
        final String username = "support-test-" + publicId;
        assertThat(adminAccountMapper.insert(new AdminAccountCreation(
                publicId, username, "$2a$12$support.integration.hash",
                "用户请求测试管理员", AdminStatus.ACTIVE))).isEqualTo(1);
        final AdminAccountRecord account = adminAccountMapper.findByUsername(username);
        return new AdminPrincipal(
                account.id(), 0, account.publicId(), account.displayName(),
                "support-admin-token", OffsetDateTime.now().plusHours(1));
    }
}
