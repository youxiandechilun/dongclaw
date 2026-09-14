package com.dongclaw.backend.module.payment.service.reconciliation;

import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.service.AdminOperationLogService;
import com.dongclaw.backend.module.payment.mapper.PaymentConfigurationMapper;
import com.dongclaw.backend.module.payment.mapper.PaymentReconciliationMapper;
import com.dongclaw.backend.module.payment.model.configuration.PaymentConfigurationRecord;
import com.dongclaw.backend.module.payment.model.reconciliation.PaymentReconciliationCreation;
import com.dongclaw.backend.module.payment.model.reconciliation.PaymentReconciliationRecord;
import com.dongclaw.backend.module.payment.model.reconciliation.PaymentReconciliationStatus;
import com.dongclaw.backend.module.payment.model.request.PaymentAdminPageQuery;
import com.dongclaw.backend.module.payment.model.request.reconciliation.CreateReconciliationRequest;
import com.dongclaw.backend.module.payment.model.response.admin.PaymentReconciliationResponse;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class PaymentReconciliationService {

    private final PaymentReconciliationMapper reconciliationMapper;
    private final PaymentConfigurationMapper configurationMapper;
    private final PaymentReconciliationWorker worker;
    private final AdminOperationLogService operationLogService;
    private final PublicIdGenerator publicIdGenerator;

    public PaymentReconciliationService(
            PaymentReconciliationMapper reconciliationMapper,
            PaymentConfigurationMapper configurationMapper,
            PaymentReconciliationWorker worker,
            AdminOperationLogService operationLogService,
            PublicIdGenerator publicIdGenerator) {
        this.reconciliationMapper = reconciliationMapper;
        this.configurationMapper = configurationMapper;
        this.worker = worker;
        this.operationLogService = operationLogService;
        this.publicIdGenerator = publicIdGenerator;
    }

    public PageResult<PaymentReconciliationResponse> page(PaymentAdminPageQuery query) {
        final long total = reconciliationMapper.count();
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        final List<PaymentReconciliationResponse> items = reconciliationMapper.page(
                        query.pageSize(), query.offset()).stream()
                .map(this::response)
                .toList();
        return PageResult.of(items, query.pageNo(), query.pageSize(), total);
    }

    public PaymentReconciliationResponse detail(String reconciliationId) {
        final PaymentReconciliationRecord record = reconciliationMapper.findByPublicId(reconciliationId);
        if (record == null) {
            throw new BusinessException(BusinessCode.PAYMENT_ORDER_NOT_FOUND, "支付对账记录不存在");
        }
        return response(record);
    }

    public PaymentReconciliationResponse create(
            CreateReconciliationRequest request,
            AdminPrincipal principal,
            String ipAddress) {
        final PaymentConfigurationRecord configuration = configurationMapper.findActiveByChannelCode(
                request.channelCode());
        if (configuration == null) {
            throw new BusinessException(BusinessCode.PAYMENT_CHANNEL_UNAVAILABLE, "支付渠道没有生效配置");
        }
        final String publicId = publicIdGenerator.generate();
        final PaymentReconciliationCreation creation = new PaymentReconciliationCreation(
                publicId, configuration.channelId(), configuration.id(), request.date(),
                PaymentReconciliationStatus.RUNNING, principal.administratorId());
        if (reconciliationMapper.insert(creation) != 1) {
            throw new BusinessException(
                    BusinessCode.RECONCILIATION_ALREADY_RUNNING, "该支付渠道和日期已经存在对账任务");
        }
        operationLogService.recordSuccess(
                principal.administratorId(), AdminOperationEventType.PAYMENT_RECONCILIATION_CREATED,
                AdminResourceType.PAYMENT_RECONCILIATION, publicId, ipAddress);
        worker.process(publicId);
        return detail(publicId);
    }

    private PaymentReconciliationResponse response(PaymentReconciliationRecord record) {
        return new PaymentReconciliationResponse(
                record.publicId(), record.channelCode(), record.configurationPublicId(),
                record.reconciliationDate(), record.status(), value(record.providerRecordCount()),
                value(record.localRecordCount()), value(record.mismatchCount()),
                value(record.providerTotalFen()), value(record.localTotalFen()),
                record.resultCode(), record.resultMessage(), record.startedAt(),
                record.completedAt(), record.createdAt());
    }

    private String value(Long value) {
        return value == null ? null : Long.toString(value);
    }
}
