package com.dongclaw.backend.module.payment.service;

import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.common.web.UserPrincipal;
import com.dongclaw.backend.module.auth.mapper.AdminAccountMapper;
import com.dongclaw.backend.module.auth.model.enums.AdminStatus;
import com.dongclaw.backend.module.auth.model.record.AdminAccountCreation;
import com.dongclaw.backend.module.auth.model.record.AdminAccountRecord;
import com.dongclaw.backend.module.payment.mapper.PaymentCallbackMapper;
import com.dongclaw.backend.module.payment.mapper.RechargeOrderMapper;
import com.dongclaw.backend.module.payment.model.callback.PaymentCallbackCreation;
import com.dongclaw.backend.module.payment.model.callback.PaymentCallbackProcessingStatus;
import com.dongclaw.backend.module.payment.model.callback.ProviderCallbackResult;
import com.dongclaw.backend.module.payment.model.callback.VerifiedPaymentNotification;
import com.dongclaw.backend.module.payment.model.configuration.PaymentChannelCode;
import com.dongclaw.backend.module.payment.model.configuration.PaymentEnvironment;
import com.dongclaw.backend.module.payment.model.invoice.InvoiceStatus;
import com.dongclaw.backend.module.payment.model.invoice.InvoiceType;
import com.dongclaw.backend.module.payment.model.order.ProviderPaymentIntent;
import com.dongclaw.backend.module.payment.model.order.RechargeOrderRecord;
import com.dongclaw.backend.module.payment.model.order.RechargeOrderStatus;
import com.dongclaw.backend.module.payment.model.refund.PaymentRefundStatus;
import com.dongclaw.backend.module.payment.model.refund.ProviderRefundQueryResult;
import com.dongclaw.backend.module.payment.model.refund.ProviderRefundState;
import com.dongclaw.backend.module.payment.model.refund.ProviderRefundResult;
import com.dongclaw.backend.module.payment.model.request.CreateRechargeOrderRequest;
import com.dongclaw.backend.module.payment.model.request.PaymentConfigurationCreateRequest;
import com.dongclaw.backend.module.payment.model.request.RechargePackageCreateRequest;
import com.dongclaw.backend.module.payment.model.request.invoice.ClientInvoiceRequest;
import com.dongclaw.backend.module.payment.model.request.invoice.InvoiceIssueRequest;
import com.dongclaw.backend.module.payment.model.response.PaymentConfigurationResponse;
import com.dongclaw.backend.module.payment.model.response.RechargePackageResponse;
import com.dongclaw.backend.module.payment.provider.PaymentValidationResult;
import com.dongclaw.backend.module.payment.service.invoice.PaymentInvoiceService;
import com.dongclaw.backend.module.payment.service.refund.PaymentRefundTransactionService;
import com.dongclaw.backend.module.payment.service.refund.PaymentRefundProviderService;
import com.dongclaw.backend.module.payment.service.refund.PaymentRefundService;
import com.dongclaw.backend.module.point.mapper.PointAccountMapper;
import com.dongclaw.backend.module.point.mapper.PointTransactionMapper;
import com.dongclaw.backend.module.point.model.record.PointAccountCreation;
import com.dongclaw.backend.module.security.model.enums.SecurityCredentialPurpose;
import com.dongclaw.backend.module.security.model.request.SecurityCredentialCreateRequest;
import com.dongclaw.backend.module.security.service.SecurityCredentialService;
import com.dongclaw.backend.module.user.mapper.AdminUserMapper;
import com.dongclaw.backend.module.user.model.enums.UserStatus;
import com.dongclaw.backend.module.user.model.record.AdminUserSummaryRecord;
import com.dongclaw.backend.module.user.model.record.UserCreation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@SpringBootTest(properties =
        "DONGCLAW_CREDENTIAL_MASTER_KEY=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=")
@Transactional
class PaymentBillingIntegrationTest {

    @Autowired private AdminAccountMapper adminAccountMapper;
    @Autowired private AdminUserMapper userMapper;
    @Autowired private PointAccountMapper accountMapper;
    @Autowired private PointTransactionMapper transactionMapper;
    @Autowired private PaymentCallbackMapper callbackMapper;
    @Autowired private RechargeOrderMapper orderMapper;
    @Autowired private SecurityCredentialService credentialService;
    @Autowired private PaymentConfigurationService configurationService;
    @Autowired private RechargePackageService packageService;
    @Autowired private RechargeOrderService orderService;
    @Autowired private PaymentCallbackSettlementService settlementService;
    @Autowired private PaymentInvoiceService invoiceService;
    @Autowired private PaymentRefundTransactionService refundTransactionService;
    @Autowired private PaymentRefundService refundService;

    @MockitoBean private PaymentProviderValidationService validationService;
    @MockitoBean private PaymentOrderProviderService orderProviderService;
    @MockitoBean private PaymentRefundProviderService refundProviderService;

    private final PublicIdGenerator ids = new PublicIdGenerator();
    private AdminPrincipal administrator;
    private UserPrincipal user;

    @BeforeEach
    void setUp() {
        administrator = createAdministrator();
        user = createUser();
        when(validationService.validate(any())).thenReturn(
                new PaymentValidationResult(true, "ALIPAY_VALIDATED", "真实协议替身校验通过"));
        when(orderProviderService.createNativeOrder(
                any(), anyString(), anyString(), anyLong(), any()))
                .thenAnswer(invocation -> new ProviderPaymentIntent(
                        true, invocation.getArgument(1), "https://qr.example.test/payment",
                        invocation.getArgument(4), "ALIPAY_ORDER_ACCEPTED", "测试替身受理"));
    }

    @Test
    void shouldSettleOnceThenInvoiceReverseAndRestoreRejectedRefund() {
        final PaymentConfigurationResponse configuration = publishConfiguration();
        final RechargePackageResponse rechargePackage = publishPackage();
        final CreateRechargeOrderRequest request = new CreateRechargeOrderRequest(
                rechargePackage.packageId(), configuration.channelId());
        final String orderId = orderService.create(user, request, "order-idempotency-001").orderId();
        orderService.createPaymentIntent(user, orderId);
        RechargeOrderRecord order = orderMapper.findByPublicId(orderId);

        final VerifiedPaymentNotification notification = notification(order, "callback-event-001", order.amountFen());
        insertCallback(notification);
        final ProviderCallbackResult first = settlementService.settle(notification);
        final ProviderCallbackResult repeated = settlementService.settle(notification);

        assertThat(first.success()).isTrue();
        assertThat(repeated.success()).isTrue();
        order = orderMapper.findByPublicId(orderId);
        assertThat(order.status()).isEqualTo(RechargeOrderStatus.CREDITED);
        assertThat(accountMapper.findByUserPublicId(user.userPublicId()).availablePoints())
                .isEqualTo(order.pointsAmount());
        assertThat(transactionMapper.findByBusinessReference("RECHARGE:" + order.orderNumber()))
                .isNotNull();

        final VerifiedPaymentNotification mismatched = notification(
                order, "callback-event-002", order.amountFen() + 1);
        insertCallback(mismatched);
        assertThat(settlementService.settle(mismatched).success()).isFalse();
        assertThat(accountMapper.findByUserPublicId(user.userPublicId()).availablePoints())
                .isEqualTo(order.pointsAmount());

        final var invoice = invoiceService.create(
                user, new ClientInvoiceRequest(
                        orderId, InvoiceType.ENTERPRISE, "测试企业", "91310000TEST",
                        "billing@example.test"), "invoice-idempotency-001");
        invoiceService.accept(invoice.invoiceRequestId(), administrator, "127.0.0.71");
        assertThat(invoiceService.issue(
                invoice.invoiceRequestId(),
                new InvoiceIssueRequest("INV-REAL-001", null, OffsetDateTime.now()),
                administrator, "127.0.0.71").status()).isEqualTo(InvoiceStatus.ISSUED);
        assertThat(invoiceService.reverse(
                invoice.invoiceRequestId(),
                new InvoiceIssueRequest("RED-REAL-001", null, OffsetDateTime.now()),
                administrator, "127.0.0.71").status()).isEqualTo(InvoiceStatus.REVERSED);

        final PaymentRefundTransactionService.Preparation preparation = refundTransactionService.prepare(
                orderId, "集成测试退款", "refund-hash-001", administrator.administratorId());
        assertThat(accountMapper.findByUserPublicId(user.userPublicId()).availablePoints()).isZero();
        assertThat(accountMapper.findByUserPublicId(user.userPublicId()).frozenPoints())
                .isEqualTo(order.pointsAmount());
        assertThat(refundTransactionService.reject(
                preparation.refund().publicId(),
                new ProviderRefundResult(false, false, null, "PROVIDER_REJECTED", "供应商拒绝"))
                .status()).isEqualTo(PaymentRefundStatus.FAILED);
        assertThat(accountMapper.findByUserPublicId(user.userPublicId()).availablePoints())
                .isEqualTo(order.pointsAmount());
        assertThat(accountMapper.findByUserPublicId(user.userPublicId()).frozenPoints()).isZero();
        assertThat(orderMapper.findByPublicId(orderId).status()).isEqualTo(RechargeOrderStatus.CREDITED);
    }

    @Test
    void shouldSynchronizePendingRefundAndRecallPointsOnce() {
        final PaymentConfigurationResponse configuration = publishConfiguration();
        final RechargePackageResponse rechargePackage = publishPackage();
        final String orderId = orderService.create(
                user, new CreateRechargeOrderRequest(
                        rechargePackage.packageId(), configuration.channelId()),
                "order-idempotency-sync-001").orderId();
        orderService.createPaymentIntent(user, orderId);
        final RechargeOrderRecord order = orderMapper.findByPublicId(orderId);
        final VerifiedPaymentNotification notification = notification(
                order, "callback-event-sync-001", order.amountFen());
        insertCallback(notification);
        assertThat(settlementService.settle(notification).success()).isTrue();

        final PaymentRefundTransactionService.Preparation preparation = refundTransactionService.prepare(
                orderId, "待确认退款同步", "refund-hash-sync-001", administrator.administratorId());
        refundTransactionService.pending(
                preparation.refund().publicId(), "provider-refund-sync-001", "WECHAT_REFUND_PROCESSING");
        when(refundProviderService.query(any(), anyString(), anyString())).thenReturn(
                new ProviderRefundQueryResult(
                        ProviderRefundState.NOT_FOUND, null, "WECHAT_REFUND_NOT_FOUND"));
        final var notFound = refundService.synchronize(
                preparation.refund().publicId(), administrator, "127.0.0.71");
        assertThat(notFound.status()).isEqualTo(PaymentRefundStatus.PROVIDER_PENDING);
        assertThat(accountMapper.findByUserPublicId(user.userPublicId()).availablePoints()).isZero();
        assertThat(accountMapper.findByUserPublicId(user.userPublicId()).frozenPoints())
                .isEqualTo(order.pointsAmount());

        when(refundProviderService.query(any(), anyString(), anyString())).thenReturn(
                new ProviderRefundQueryResult(
                        ProviderRefundState.SUCCEEDED, "provider-refund-sync-001",
                        "WECHAT_REFUND_SUCCESS"));

        final var first = refundService.synchronize(
                preparation.refund().publicId(), administrator, "127.0.0.71");
        final var repeated = refundService.synchronize(
                preparation.refund().publicId(), administrator, "127.0.0.71");

        assertThat(first.status()).isEqualTo(PaymentRefundStatus.SUCCEEDED);
        assertThat(repeated.status()).isEqualTo(PaymentRefundStatus.SUCCEEDED);
        assertThat(orderMapper.findByPublicId(orderId).status()).isEqualTo(RechargeOrderStatus.REFUNDED);
        assertThat(accountMapper.findByUserPublicId(user.userPublicId()).availablePoints()).isZero();
        assertThat(accountMapper.findByUserPublicId(user.userPublicId()).frozenPoints()).isZero();
        assertThat(transactionMapper.findByBusinessReference(
                "REFUND:" + preparation.refund().refundNumber())).isNotNull();
    }

    @Test
    void shouldRemovePackagesInEveryLifecycleStateWithoutBreakingOrders() {
        final RechargePackageResponse draft = packageService.create(
                new RechargePackageCreateRequest(
                        "REMOVE_DRAFT", "待删除草稿", 100L, 10L, 0L,
                        false, null, null, null), administrator, "127.0.0.71");
        packageService.remove(draft.packageId(), administrator, "127.0.0.71");
        assertThatThrownBy(() -> packageService.detail(draft.packageId()))
                .hasMessage("充值套餐不存在");

        final PaymentConfigurationResponse configuration = publishConfiguration();
        final RechargePackageResponse active = packageService.create(
                new RechargePackageCreateRequest(
                        "REMOVE_ACTIVE", "有历史订单套餐", 200L, 20L, 5L,
                        false, null, null, null), administrator, "127.0.0.71");
        final RechargePackageResponse published = packageService.publish(
                active.packageId(), administrator, "127.0.0.71");
        final String orderId = orderService.create(
                user, new CreateRechargeOrderRequest(
                        published.packageId(), configuration.channelId()),
                "order-idempotency-remove-001").orderId();

        packageService.remove(published.packageId(), administrator, "127.0.0.71");

        assertThatThrownBy(() -> packageService.detail(published.packageId()))
                .hasMessage("充值套餐不存在");
        assertThat(packageService.activeRecords())
                .noneMatch(item -> item.publicId().equals(published.packageId()));
        assertThat(orderMapper.findByPublicId(orderId)).isNotNull();
    }

    private PaymentConfigurationResponse publishConfiguration() {
        final String credentialId = credentialService.create(
                new SecurityCredentialCreateRequest(
                        SecurityCredentialPurpose.PAYMENT_PRIVATE_KEY, "integration-private-key", null),
                administrator, "127.0.0.71").credentialId();
        final PaymentConfigurationResponse draft = configurationService.create(
                new PaymentConfigurationCreateRequest(
                        PaymentChannelCode.ALIPAY, PaymentEnvironment.SANDBOX,
                        "integration-app", null, null, credentialId, null,
                        "integration-public-key", "https://example.test/payment/callback",
                        true, true, null), administrator, "127.0.0.71");
        configurationService.validate(draft.configurationId(), administrator, "127.0.0.71");
        return configurationService.publish(draft.configurationId(), administrator, "127.0.0.71");
    }

    private RechargePackageResponse publishPackage() {
        final RechargePackageResponse draft = packageService.create(
                new RechargePackageCreateRequest(
                        "INTEGRATION_100", "集成测试套餐", 990L, 100L, 20L,
                        true, null, null, null), administrator, "127.0.0.71");
        return packageService.publish(draft.packageId(), administrator, "127.0.0.71");
    }

    private VerifiedPaymentNotification notification(
            RechargeOrderRecord order,
            String eventId,
            long amountFen) {
        return new VerifiedPaymentNotification(
                order.paymentConfigurationId() == 0 ? 0 : configurationService
                        .requiredById(order.paymentConfigurationId()).channelId(),
                order.paymentConfigurationId(), order.paymentChannel(), eventId,
                "provider-" + order.orderNumber(), order.orderNumber(), "TRADE_SUCCESS",
                amountFen, OffsetDateTime.now(), "a".repeat(64));
    }

    private void insertCallback(VerifiedPaymentNotification notification) {
        assertThat(callbackMapper.insert(new PaymentCallbackCreation(
                ids.generate(), notification.channelId(), notification.configurationId(),
                notification.providerEventId(), notification.providerOrderId(),
                notification.merchantOrderNumber(), notification.eventType(),
                notification.amountFen(), notification.paidAt(), notification.payloadSha256(),
                true, PaymentCallbackProcessingStatus.RECEIVED, null, null, null))).isEqualTo(1);
    }

    private AdminPrincipal createAdministrator() {
        final String publicId = ids.generate();
        final String username = "payment-integration-" + publicId;
        assertThat(adminAccountMapper.insert(new AdminAccountCreation(
                publicId, username, "$2a$12$payment.integration.hash",
                "支付集成测试管理员", AdminStatus.ACTIVE))).isEqualTo(1);
        final AdminAccountRecord account = adminAccountMapper.findByUsername(username);
        return new AdminPrincipal(account.id(), 0, account.publicId(), account.displayName(),
                "payment-integration-token", OffsetDateTime.now().plusHours(1));
    }

    private UserPrincipal createUser() {
        final String publicId = ids.generate();
        assertThat(userMapper.insert(new UserCreation(
                publicId, "payment-" + publicId + "@example.test", null,
                "$2a$12$payment.user.hash", UserStatus.ACTIVE))).isEqualTo(1);
        final AdminUserSummaryRecord created = userMapper.findSummaryByPublicId(publicId);
        assertThat(accountMapper.insert(new PointAccountCreation(created.id(), 0, 0))).isEqualTo(1);
        return new UserPrincipal(created.id(), 0, publicId, ids.generate(), OffsetDateTime.now().plusHours(1));
    }
}
