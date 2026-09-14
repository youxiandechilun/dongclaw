package com.dongclaw.backend.module.point.service;

import com.dongclaw.backend.common.api.SortDirection;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.auth.mapper.AdminAccountMapper;
import com.dongclaw.backend.module.auth.model.enums.AdminStatus;
import com.dongclaw.backend.module.auth.model.record.AdminAccountCreation;
import com.dongclaw.backend.module.auth.model.record.AdminAccountRecord;
import com.dongclaw.backend.module.point.mapper.PointAccountMapper;
import com.dongclaw.backend.module.point.model.record.PointAccountCreation;
import com.dongclaw.backend.module.point.model.request.PointTransactionPageQuery;
import com.dongclaw.backend.module.point.model.request.UserPointAdjustmentRequest;
import com.dongclaw.backend.module.point.model.response.PointAdjustmentResponse;
import com.dongclaw.backend.module.user.mapper.AdminUserMapper;
import com.dongclaw.backend.module.user.mapper.DeviceBindingMapper;
import com.dongclaw.backend.module.user.model.enums.DeviceBindingStatus;
import com.dongclaw.backend.module.user.model.enums.DeviceStatus;
import com.dongclaw.backend.module.user.model.enums.UserStatus;
import com.dongclaw.backend.module.user.model.record.AdminUserSummaryRecord;
import com.dongclaw.backend.module.user.model.record.DeviceBindingCreation;
import com.dongclaw.backend.module.user.model.record.UsbDeviceCreation;
import com.dongclaw.backend.module.user.model.record.UserCreation;
import com.dongclaw.backend.module.user.model.request.AdminUserPageQuery;
import com.dongclaw.backend.module.user.model.request.DeviceBindingFreezeRequest;
import com.dongclaw.backend.module.user.model.request.DeviceRebindingApprovalRequest;
import com.dongclaw.backend.module.user.model.request.UserStatusActionRequest;
import com.dongclaw.backend.module.user.service.AdminUserService;
import com.dongclaw.backend.module.user.service.DeviceBindingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class UserPointIntegrationTest {

    @Autowired
    private AdminAccountMapper adminAccountMapper;
    @Autowired
    private AdminUserMapper adminUserMapper;
    @Autowired
    private DeviceBindingMapper deviceBindingMapper;
    @Autowired
    private PointAccountMapper pointAccountMapper;
    @Autowired
    private AdminUserService adminUserService;
    @Autowired
    private DeviceBindingService deviceBindingService;
    @Autowired
    private AdminPointService adminPointService;

    private final PublicIdGenerator publicIdGenerator = new PublicIdGenerator();

    private AdminPrincipal principal;
    private String userPublicId;
    private String bindingPublicId;

    @BeforeEach
    void setUp() {
        principal = createAdministrator();
        userPublicId = createUserAndPointAccount();
        bindingPublicId = createDeviceBinding();
    }

    @Test
    void shouldOperateUserDeviceAndIdempotentPointAdjustmentAgainstMySql() {
        final AdminUserPageQuery userQuery = new AdminUserPageQuery(
                1, 20, userPublicId, null, "createdAt", SortDirection.DESC);
        assertThat(adminUserService.page(userQuery).items()).hasSize(1);
        assertThat(adminUserService.detail(userPublicId).availablePoints()).isEqualTo("1000");

        assertThat(adminUserService.freeze(
                userPublicId,
                new UserStatusActionRequest("风险核对"),
                principal,
                "127.0.0.31").status()).isEqualTo(UserStatus.FROZEN);
        assertThat(adminUserService.unfreeze(
                userPublicId,
                new UserStatusActionRequest("核对完成"),
                principal,
                "127.0.0.31").status()).isEqualTo(UserStatus.ACTIVE);

        assertThat(deviceBindingService.findByUser(userPublicId)).hasSize(1);
        assertThat(deviceBindingService.freeze(
                userPublicId,
                bindingPublicId,
                new DeviceBindingFreezeRequest("设备损坏"),
                principal,
                "127.0.0.31").status()).isEqualTo(DeviceBindingStatus.FROZEN);
        assertThat(deviceBindingService.approveRebinding(
                userPublicId,
                new DeviceRebindingApprovalRequest(bindingPublicId, "身份已人工核验", 12),
                principal,
                "127.0.0.31").sourceBindingId()).isEqualTo(bindingPublicId);

        final UserPointAdjustmentRequest adjustment = new UserPointAdjustmentRequest(
                "500", "人工补发", "TEST-POINT-" + userPublicId, "0");
        final PointAdjustmentResponse first = adminPointService.adjust(
                userPublicId, adjustment, "idem-" + userPublicId, principal, "127.0.0.31");
        final PointAdjustmentResponse repeated = adminPointService.adjust(
                userPublicId, adjustment, "idem-" + userPublicId, principal, "127.0.0.31");

        assertThat(first.balanceBefore()).isEqualTo("1000");
        assertThat(first.balanceAfter()).isEqualTo("1500");
        assertThat(first.accountVersion()).isEqualTo("1");
        assertThat(repeated).isEqualTo(first);
        assertThat(adminPointService.pageByUser(
                userPublicId,
                new PointTransactionPageQuery(1, 20, null, null, null, null, null))
                .items()).hasSize(1);

        final UserPointAdjustmentRequest changedRequest = new UserPointAdjustmentRequest(
                "600", "不同请求", "TEST-OTHER-" + userPublicId, "0");
        assertThatThrownBy(() -> adminPointService.adjust(
                userPublicId,
                changedRequest,
                "idem-" + userPublicId,
                principal,
                "127.0.0.31"))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.code())
                                .isEqualTo(BusinessCode.COMMON_IDEMPOTENCY_CONFLICT));
    }

    private AdminPrincipal createAdministrator() {
        final String publicId = publicIdGenerator.generate();
        final String username = "user-point-test-" + publicId;
        assertThat(adminAccountMapper.insert(new AdminAccountCreation(
                publicId,
                username,
                "$2a$12$user.point.integration.test.hash",
                "用户积分集成测试管理员",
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

    private String createUserAndPointAccount() {
        final String publicId = publicIdGenerator.generate();
        assertThat(adminUserMapper.insert(new UserCreation(
                publicId,
                "test-" + publicId + "@example.com",
                null,
                "$2a$12$user.integration.test.hash",
                UserStatus.ACTIVE))).isEqualTo(1);
        final AdminUserSummaryRecord user = adminUserMapper.findSummaryByPublicId(publicId);
        assertThat(pointAccountMapper.insert(new PointAccountCreation(user.id(), 1000, 0))).isEqualTo(1);
        return publicId;
    }

    private String createDeviceBinding() {
        final String devicePublicId = publicIdGenerator.generate();
        final String factoryCode = "FACTORY-" + devicePublicId;
        assertThat(deviceBindingMapper.insertDevice(new UsbDeviceCreation(
                devicePublicId,
                factoryCode,
                "a".repeat(64),
                "TEST-BATCH",
                DeviceStatus.ACTIVE))).isEqualTo(1);
        final Long deviceId = deviceBindingMapper.findDeviceIdByPublicId(devicePublicId);
        final long userId = adminUserMapper.findSummaryByPublicId(userPublicId).id();
        final String publicId = publicIdGenerator.generate();
        assertThat(deviceBindingMapper.insertBinding(new DeviceBindingCreation(
                publicId,
                userId,
                deviceId,
                DeviceBindingStatus.ACTIVE))).isEqualTo(1);
        return publicId;
    }
}
