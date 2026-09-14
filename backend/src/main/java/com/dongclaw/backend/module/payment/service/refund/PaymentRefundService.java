package com.dongclaw.backend.module.payment.service.refund;

import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.service.AdminOperationLogService;
import com.dongclaw.backend.module.payment.model.refund.PaymentRefundRecord;
import com.dongclaw.backend.module.payment.model.refund.ProviderRefundQueryResult;
import com.dongclaw.backend.module.payment.model.refund.ProviderRefundResult;
import com.dongclaw.backend.module.payment.model.request.PaymentRefundRequest;
import com.dongclaw.backend.module.payment.model.response.admin.PaymentRefundResponse;
import com.dongclaw.backend.module.payment.provider.PaymentProviderCommunicationException;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

@Service
public class PaymentRefundService {

    private final PaymentRefundTransactionService transactionService;
    private final PaymentRefundProviderService providerService;
    private final AdminOperationLogService operationLogService;

    public PaymentRefundService(
            PaymentRefundTransactionService transactionService,
            PaymentRefundProviderService providerService,
            AdminOperationLogService operationLogService) {
        this.transactionService = transactionService;
        this.providerService = providerService;
        this.operationLogService = operationLogService;
    }

    public PaymentRefundResponse request(
            String orderId,
            PaymentRefundRequest request,
            String idempotencyKey,
            AdminPrincipal principal,
            String ipAddress) {
        final PaymentRefundTransactionService.Preparation preparation = transactionService.prepare(
                orderId, request.reason().strip(), hash(orderId, idempotencyKey),
                principal.administratorId());
        if (!preparation.created()) {
            return response(preparation.refund(), orderId);
        }
        PaymentRefundRecord resolved;
        try {
            final ProviderRefundResult provider = providerService.refund(
                    preparation.configuration(), preparation.order().orderNumber(),
                    preparation.refund().refundNumber(), preparation.refund().reason(),
                    preparation.refund().amountFen());
            if (!provider.accepted()) {
                resolved = transactionService.reject(preparation.refund().publicId(), provider);
            } else if (provider.completed()) {
                resolved = transactionService.succeed(preparation.refund().publicId(), provider);
            } else {
                resolved = transactionService.pending(
                        preparation.refund().publicId(), provider.providerRefundId(), provider.resultCode());
            }
        } catch (PaymentProviderCommunicationException exception) {
            resolved = transactionService.pending(
                    preparation.refund().publicId(), null, "PAYMENT_PROVIDER_RESULT_UNKNOWN");
        } catch (RuntimeException exception) {
            resolved = transactionService.pending(
                    preparation.refund().publicId(), null, "PAYMENT_LOCAL_FINALIZATION_PENDING");
        }
        operationLogService.recordSuccess(
                principal.administratorId(), AdminOperationEventType.PAYMENT_REFUND_REQUESTED,
                AdminResourceType.PAYMENT_REFUND, resolved.publicId(), ipAddress);
        return response(resolved, orderId);
    }

    public PaymentRefundResponse synchronize(
            String refundId,
            AdminPrincipal principal,
            String ipAddress) {
        final PaymentRefundTransactionService.Synchronization preparation =
                transactionService.prepareSynchronization(refundId);
        if (!preparation.queryRequired()) {
            return response(preparation.refund(), preparation.order().publicId());
        }
        PaymentRefundRecord resolved;
        try {
            final ProviderRefundQueryResult provider = providerService.query(
                    preparation.configuration(), preparation.order().orderNumber(),
                    preparation.refund().refundNumber());
            resolved = switch (provider.state()) {
                case SUCCEEDED -> transactionService.succeed(
                        refundId, providerResult(provider, true, true));
                case FAILED -> transactionService.reject(
                        refundId, providerResult(provider, false, false));
                case PROCESSING, NOT_FOUND -> transactionService.pending(
                        refundId, preferredProviderRefundId(preparation.refund(), provider),
                        provider.resultCode());
            };
        } catch (PaymentProviderCommunicationException exception) {
            resolved = transactionService.pending(
                    refundId, preparation.refund().providerRefundId(),
                    "PAYMENT_PROVIDER_QUERY_UNAVAILABLE");
        }
        operationLogService.recordSuccess(
                principal.administratorId(), AdminOperationEventType.PAYMENT_REFUND_SYNCHRONIZED,
                AdminResourceType.PAYMENT_REFUND, resolved.publicId(), ipAddress);
        return response(resolved, preparation.order().publicId());
    }

    private PaymentRefundResponse response(PaymentRefundRecord refund, String orderId) {
        return new PaymentRefundResponse(
                refund.publicId(), refund.refundNumber(), orderId,
                Long.toString(refund.amountFen()), Long.toString(refund.pointsRecalled()),
                refund.status(), refund.providerRefundId(), refund.providerResultCode(),
                refund.requestedAt(), refund.completedAt(), refund.failedAt());
    }

    private ProviderRefundResult providerResult(
            ProviderRefundQueryResult query,
            boolean accepted,
            boolean completed) {
        return new ProviderRefundResult(
                accepted, completed, query.providerRefundId(), query.resultCode(), query.resultCode());
    }

    private String preferredProviderRefundId(
            PaymentRefundRecord refund,
            ProviderRefundQueryResult query) {
        return query.providerRefundId() == null
                ? refund.providerRefundId() : query.providerRefundId();
    }

    private String hash(String orderId, String idempotencyKey) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(
                    (orderId + ":" + idempotencyKey).getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("退款幂等摘要算法不可用", exception);
        }
    }
}
