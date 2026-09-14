package com.dongclaw.backend.module.payment.service.reconciliation;

import com.dongclaw.backend.module.payment.mapper.PaymentConfigurationMapper;
import com.dongclaw.backend.module.payment.mapper.PaymentReconciliationMapper;
import com.dongclaw.backend.module.payment.model.configuration.PaymentConfigurationRecord;
import com.dongclaw.backend.module.payment.model.reconciliation.PaymentReconciliationRecord;
import com.dongclaw.backend.module.payment.model.reconciliation.PaymentReconciliationStatus;
import com.dongclaw.backend.module.payment.model.reconciliation.ProviderTradeStatus;
import com.dongclaw.backend.module.payment.model.reconciliation.ReconciliationOrderRecord;
import com.dongclaw.backend.module.payment.provider.PaymentTradeQueryClient;
import com.dongclaw.backend.module.security.model.enums.SecurityCredentialPurpose;
import com.dongclaw.backend.module.security.service.SecurityCredentialService;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;

@Service
public class PaymentReconciliationWorker {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final PaymentReconciliationMapper reconciliationMapper;
    private final PaymentConfigurationMapper configurationMapper;
    private final SecurityCredentialService credentialService;
    private final PaymentTradeQueryClient tradeQueryClient;

    public PaymentReconciliationWorker(
            PaymentReconciliationMapper reconciliationMapper,
            PaymentConfigurationMapper configurationMapper,
            SecurityCredentialService credentialService,
            PaymentTradeQueryClient tradeQueryClient) {
        this.reconciliationMapper = reconciliationMapper;
        this.configurationMapper = configurationMapper;
        this.credentialService = credentialService;
        this.tradeQueryClient = tradeQueryClient;
    }

    @Async
    public void process(String reconciliationId) {
        final PaymentReconciliationRecord reconciliation = reconciliationMapper.findByPublicId(reconciliationId);
        if (reconciliation == null || reconciliation.status() != PaymentReconciliationStatus.RUNNING) {
            return;
        }
        final PaymentConfigurationRecord configuration = configurationMapper.findById(
                reconciliation.configurationId());
        final List<ReconciliationOrderRecord> orders = reconciliationMapper.ordersForDate(
                reconciliation.channelId(), reconciliation.reconciliationDate());
        long providerCount = 0;
        long providerTotal = 0;
        long localTotal = orders.stream().mapToLong(ReconciliationOrderRecord::amountFen).sum();
        long mismatches = 0;
        char[] privateKey = null;
        try {
            if (configuration == null) {
                throw new IllegalStateException("对账关联支付配置不存在");
            }
            privateKey = credentialService.resolveActive(
                    configuration.privateKeyCredentialPublicId(),
                    SecurityCredentialPurpose.PAYMENT_PRIVATE_KEY);
            for (ReconciliationOrderRecord order : orders) {
                final ProviderTradeStatus provider = tradeQueryClient.query(
                        configuration, privateKey, order.orderNumber());
                if (provider.found()) {
                    providerCount++;
                    providerTotal = Math.addExact(providerTotal, provider.amountFen());
                }
                if (!provider.found() || !provider.paid() || provider.amountFen() != order.amountFen()
                        || provider.providerOrderId() == null
                        || !provider.providerOrderId().equals(order.providerOrderId())) {
                    mismatches++;
                }
            }
            final PaymentReconciliationStatus status = mismatches == 0
                    ? PaymentReconciliationStatus.COMPLETED
                    : PaymentReconciliationStatus.COMPLETED_WITH_MISMATCH;
            reconciliationMapper.complete(
                    reconciliationId, status, providerCount, orders.size(), mismatches,
                    providerTotal, localTotal,
                    mismatches == 0 ? "PAYMENT_RECONCILIATION_MATCHED" : "PAYMENT_RECONCILIATION_MISMATCH",
                    mismatches == 0 ? "供应商真实查询结果与本地订单一致" : "供应商真实查询结果存在差异",
                    OffsetDateTime.now(BUSINESS_ZONE));
        } catch (RuntimeException exception) {
            reconciliationMapper.complete(
                    reconciliationId, PaymentReconciliationStatus.FAILED,
                    providerCount, orders.size(), mismatches, providerTotal, localTotal,
                    "PAYMENT_RECONCILIATION_PROVIDER_FAILED", "支付供应商真实查询未能完成",
                    OffsetDateTime.now(BUSINESS_ZONE));
        } finally {
            if (privateKey != null) {
                Arrays.fill(privateKey, '\0');
            }
        }
    }
}
