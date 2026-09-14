package com.dongclaw.backend.module.payment.service;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.media.QrCodeDataUriService;
import com.dongclaw.backend.common.web.UserPrincipal;
import com.dongclaw.backend.module.payment.mapper.RechargeOrderMapper;
import com.dongclaw.backend.module.payment.model.configuration.PaymentConfigurationRecord;
import com.dongclaw.backend.module.payment.model.order.ProviderPaymentIntent;
import com.dongclaw.backend.module.payment.model.order.ProviderOrderCloseResult;
import com.dongclaw.backend.module.payment.model.order.RechargeOrderCreation;
import com.dongclaw.backend.module.payment.model.order.RechargeOrderRecord;
import com.dongclaw.backend.module.payment.model.order.RechargeOrderStatus;
import com.dongclaw.backend.module.payment.model.recharge.RechargePackageRecord;
import com.dongclaw.backend.module.payment.model.request.CreateRechargeOrderRequest;
import com.dongclaw.backend.module.payment.model.response.ClientRechargeOrderResponse;
import com.dongclaw.backend.module.payment.model.response.ClientRechargePackageResponse;
import com.dongclaw.backend.module.payment.model.response.PaymentChannelOptionResponse;
import com.dongclaw.backend.module.payment.model.response.PaymentIntentResponse;
import com.dongclaw.backend.module.payment.model.response.RechargeCatalogResponse;
import com.dongclaw.backend.module.payment.provider.PaymentProviderCommunicationException;
import com.dongclaw.backend.module.payment.model.response.client.PaymentSettlementResponse;
import com.dongclaw.backend.module.payment.model.response.client.PaymentStatusPollResponse;
import com.dongclaw.backend.module.point.mapper.PointAccountMapper;
import com.dongclaw.backend.module.point.model.record.PointAccountRecord;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.HexFormat;
import java.util.List;

@Service
public class RechargeOrderService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");
    private static final int PAYMENT_INTENT_MINUTES = 30;

    private final RechargeOrderMapper orderMapper;
    private final RechargePackageService packageService;
    private final PaymentConfigurationService configurationService;
    private final PaymentOrderProviderService providerService;
    private final QrCodeDataUriService qrCodeService;
    private final PointAccountMapper pointAccountMapper;
    private final PublicIdGenerator publicIdGenerator;

    public RechargeOrderService(
            RechargeOrderMapper orderMapper,
            RechargePackageService packageService,
            PaymentConfigurationService configurationService,
            PaymentOrderProviderService providerService,
            QrCodeDataUriService qrCodeService,
            PointAccountMapper pointAccountMapper,
            PublicIdGenerator publicIdGenerator) {
        this.orderMapper = orderMapper;
        this.packageService = packageService;
        this.configurationService = configurationService;
        this.providerService = providerService;
        this.qrCodeService = qrCodeService;
        this.pointAccountMapper = pointAccountMapper;
        this.publicIdGenerator = publicIdGenerator;
    }

    public RechargeCatalogResponse catalog() {
        final List<ClientRechargePackageResponse> packages = packageService.activeRecords().stream()
                .map(item -> new ClientRechargePackageResponse(
                        item.publicId(), item.title(), Long.toString(item.basePoints()),
                        Long.toString(item.bonusPoints()), Long.toString(item.priceFen()),
                        item.recommended()))
                .toList();
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        final List<PaymentChannelOptionResponse> channels = configurationService.activeConfigurations()
                .stream()
                .map(configuration -> channelOption(configuration, now))
                .toList();
        return new RechargeCatalogResponse(packages, channels, null);
    }

    @Transactional
    public ClientRechargeOrderResponse create(
            UserPrincipal principal,
            CreateRechargeOrderRequest request,
            String idempotencyKey) {
        final String keyHash = idempotencyHash(principal.userId(), idempotencyKey);
        final RechargeOrderRecord existing = orderMapper.findByIdempotency(principal.userId(), keyHash);
        if (existing != null) {
            return resolveExisting(existing, request);
        }
        final RechargePackageRecord selectedPackage = packageService.activeRequired(request.packageId());
        final PaymentConfigurationRecord configuration = configurationService
                .activeRequiredByChannelId(request.channelId());
        enforcePurchaseLimit(principal.userId(), selectedPackage);
        final String publicId = publicIdGenerator.generate();
        final RechargeOrderCreation creation = new RechargeOrderCreation(
                publicId,
                "DC" + publicId,
                principal.userId(),
                selectedPackage.id(),
                configuration.id(),
                selectedPackage.priceFen(),
                selectedPackage.basePoints(),
                selectedPackage.bonusPoints(),
                selectedPackage.totalPoints(),
                configuration.channelCode(),
                keyHash,
                RechargeOrderStatus.PENDING);
        if (orderMapper.insert(creation) != 1) {
            final RechargeOrderRecord concurrent = orderMapper.findByIdempotency(
                    principal.userId(), keyHash);
            if (concurrent == null) {
                throw new BusinessException(
                        BusinessCode.COMMON_IDEMPOTENCY_CONFLICT,
                        "充值订单幂等请求状态暂不可用，请稍后重试");
            }
            return resolveExisting(concurrent, request);
        }
        return response(required(publicId, principal.userId()));
    }

    public PaymentIntentResponse createPaymentIntent(UserPrincipal principal, String orderId) {
        RechargeOrderRecord order = required(orderId, principal.userId());
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        if (order.status() == RechargeOrderStatus.PAYING
                && order.paymentExpiresAt() != null
                && order.paymentExpiresAt().isAfter(now)
                && order.paymentQrContent() != null) {
            return intentResponse(order);
        }
        if (order.status() != RechargeOrderStatus.PENDING) {
            throw statusConflict("当前订单状态不能创建支付意图");
        }
        final PaymentConfigurationRecord configuration = configurationService
                .activeRequiredByChannelId(order.paymentChannelPublicId());
        if (configuration.id() != order.paymentConfigurationId()) {
            throw new BusinessException(
                    BusinessCode.PAYMENT_CHANNEL_UNAVAILABLE,
                    "订单使用的支付配置已经停用，请关闭订单后重新下单");
        }
        final OffsetDateTime expiresAt = now.plusMinutes(PAYMENT_INTENT_MINUTES);
        final ProviderPaymentIntent providerIntent;
        try {
            providerIntent = providerService.createNativeOrder(
                    configuration,
                    order.orderNumber(),
                    "dongclaw 积分充值 - " + order.packageTitle(),
                    order.amountFen(),
                    expiresAt);
        } catch (PaymentProviderCommunicationException exception) {
            throw new BusinessException(BusinessCode.PAYMENT_CHANNEL_UNAVAILABLE, "支付供应商连接失败，请稍后重试");
        }
        if (!providerIntent.accepted()) {
            orderMapper.markPaymentFailed(order.id(), order.version(), providerIntent.resultCode());
            throw new BusinessException(BusinessCode.PAYMENT_CHANNEL_UNAVAILABLE, providerIntent.resultMessage());
        }
        if (orderMapper.markPaying(
                order.id(), order.version(), providerIntent.providerOrderId(),
                providerIntent.qrCodeContent(), providerIntent.expiresAt()) != 1) {
            order = required(orderId, principal.userId());
            if (order.status() == RechargeOrderStatus.PAYING && order.paymentQrContent() != null) {
                return intentResponse(order);
            }
            throw new BusinessException(BusinessCode.COMMON_VERSION_CONFLICT, "订单状态已经变化，请刷新后重试");
        }
        return intentResponse(required(orderId, principal.userId()));
    }

    public PaymentStatusPollResponse status(UserPrincipal principal, String orderId) {
        final RechargeOrderRecord order = required(orderId, principal.userId());
        if (!terminal(order.status())) {
            return new PaymentStatusPollResponse(order.status(), null, 1_500);
        }
        final PointAccountRecord account = pointAccountMapper.findByUserPublicId(principal.userPublicId());
        if (account == null) {
            throw new IllegalStateException("充值订单关联的积分账户不存在");
        }
        final long credited = order.status() == RechargeOrderStatus.CREDITED
                ? order.pointsAmount()
                : 0;
        return new PaymentStatusPollResponse(
                order.status(),
                new PaymentSettlementResponse(
                        response(order), Long.toString(credited),
                        Long.toString(account.availablePoints()), order.failureCode()),
                null);
    }

    public PageResult<ClientRechargeOrderResponse> page(UserPrincipal principal, PageQuery query) {
        final long total = orderMapper.countByUser(principal.userId());
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        final List<ClientRechargeOrderResponse> items = orderMapper.pageByUser(
                        principal.userId(), query.pageSize(), query.offset())
                .stream()
                .map(this::response)
                .toList();
        return PageResult.of(items, query.pageNo(), query.pageSize(), total);
    }

    @Transactional
    public ClientRechargeOrderResponse close(UserPrincipal principal, String orderId) {
        final RechargeOrderRecord order = required(orderId, principal.userId());
        if (order.status() != RechargeOrderStatus.PENDING
                && order.status() != RechargeOrderStatus.PAYING) {
            throw statusConflict("当前订单状态不能关闭");
        }
        if (order.status() == RechargeOrderStatus.PAYING) {
            final PaymentConfigurationRecord configuration = configurationService
                    .requiredById(order.paymentConfigurationId());
            final ProviderOrderCloseResult providerResult;
            try {
                providerResult = providerService.close(configuration, order.orderNumber());
            } catch (PaymentProviderCommunicationException exception) {
                throw new BusinessException(
                        BusinessCode.PAYMENT_CHANNEL_UNAVAILABLE, "支付供应商关闭订单结果未知，请稍后重试");
            }
            if (!providerResult.closed()) {
                throw new BusinessException(BusinessCode.PAYMENT_STATUS_CONFLICT, providerResult.resultMessage());
            }
        }
        if (orderMapper.close(
                order.id(), order.version(), OffsetDateTime.now(BUSINESS_ZONE)) != 1) {
            throw new BusinessException(BusinessCode.COMMON_VERSION_CONFLICT, "订单状态已经变化，请刷新后重试");
        }
        return response(required(orderId, principal.userId()));
    }

    private PaymentChannelOptionResponse channelOption(
            PaymentConfigurationRecord configuration,
            OffsetDateTime now) {
        final boolean certificateUsable = configuration.certificateExpiresAt() == null
                || configuration.certificateExpiresAt().isAfter(now);
        final boolean available = configuration.createOrderEnabled() && certificateUsable;
        return new PaymentChannelOptionResponse(
                configuration.channelPublicId(), configuration.channelName(), available,
                available ? null : certificateUsable ? "渠道已暂停创建订单" : "支付平台证书已过期");
    }

    private void enforcePurchaseLimit(long userId, RechargePackageRecord selectedPackage) {
        if (selectedPackage.purchaseLimitPerUser() != null
                && orderMapper.countPurchases(userId, selectedPackage.id())
                >= selectedPackage.purchaseLimitPerUser()) {
            throw new BusinessException(BusinessCode.RECHARGE_PACKAGE_INVALID, "该充值套餐的购买次数已达到限制");
        }
    }

    private ClientRechargeOrderResponse resolveExisting(
            RechargeOrderRecord existing,
            CreateRechargeOrderRequest request) {
        if (!existing.packagePublicId().equals(request.packageId())
                || !existing.paymentChannelPublicId().equals(request.channelId())) {
            throw new BusinessException(
                    BusinessCode.COMMON_IDEMPOTENCY_CONFLICT,
                    "同一幂等键不能用于不同的充值订单请求");
        }
        return response(existing);
    }

    private RechargeOrderRecord required(String orderId, long userId) {
        final RechargeOrderRecord order = orderMapper.findByPublicIdAndUser(orderId, userId);
        if (order == null) {
            throw new BusinessException(BusinessCode.PAYMENT_ORDER_NOT_FOUND, "充值订单不存在");
        }
        return order;
    }

    private ClientRechargeOrderResponse response(RechargeOrderRecord order) {
        return new ClientRechargeOrderResponse(
                order.publicId(), order.orderNumber(), Long.toString(order.amountFen()),
                Long.toString(order.basePoints()), Long.toString(order.bonusPoints()),
                order.channelName(), order.status(), order.invoiceIssued(), order.createdAt());
    }

    private PaymentIntentResponse intentResponse(RechargeOrderRecord order) {
        return new PaymentIntentResponse(
                order.publicId(), order.orderNumber(), order.channelName(),
                Long.toString(order.amountFen()), qrCodeService.render(order.paymentQrContent()),
                order.paymentExpiresAt());
    }

    private String idempotencyHash(long userId, String key) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(
                    (userId + ":" + key).getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("订单幂等摘要算法不可用", exception);
        }
    }

    private BusinessException statusConflict(String message) {
        return new BusinessException(BusinessCode.PAYMENT_STATUS_CONFLICT, message);
    }

    private boolean terminal(RechargeOrderStatus status) {
        return status == RechargeOrderStatus.CREDITED
                || status == RechargeOrderStatus.PAYMENT_FAILED
                || status == RechargeOrderStatus.CLOSED
                || status == RechargeOrderStatus.REFUNDED
                || status == RechargeOrderStatus.CALLBACK_ERROR;
    }
}
