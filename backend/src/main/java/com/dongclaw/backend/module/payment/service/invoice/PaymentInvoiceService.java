package com.dongclaw.backend.module.payment.service.invoice;

import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.common.web.UserPrincipal;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.service.AdminOperationLogService;
import com.dongclaw.backend.module.payment.mapper.PaymentInvoiceMapper;
import com.dongclaw.backend.module.payment.mapper.RechargeOrderMapper;
import com.dongclaw.backend.module.payment.model.invoice.InvoiceIssueCreation;
import com.dongclaw.backend.module.payment.model.invoice.InvoiceIssueRecordType;
import com.dongclaw.backend.module.payment.model.invoice.InvoiceRequestCreation;
import com.dongclaw.backend.module.payment.model.invoice.InvoiceRequestRecord;
import com.dongclaw.backend.module.payment.model.invoice.InvoiceStatus;
import com.dongclaw.backend.module.payment.model.invoice.InvoiceType;
import com.dongclaw.backend.module.payment.model.order.RechargeOrderRecord;
import com.dongclaw.backend.module.payment.model.order.RechargeOrderStatus;
import com.dongclaw.backend.module.payment.model.request.PaymentAdminPageQuery;
import com.dongclaw.backend.module.payment.model.request.invoice.ClientInvoiceRequest;
import com.dongclaw.backend.module.payment.model.request.invoice.InvoiceIssueRequest;
import com.dongclaw.backend.module.payment.model.response.admin.AdminInvoiceRequestResponse;
import com.dongclaw.backend.module.payment.model.response.client.InvoiceRecordResponse;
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
public class PaymentInvoiceService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final PaymentInvoiceMapper invoiceMapper;
    private final RechargeOrderMapper orderMapper;
    private final PublicIdGenerator publicIdGenerator;
    private final AdminOperationLogService operationLogService;

    public PaymentInvoiceService(
            PaymentInvoiceMapper invoiceMapper,
            RechargeOrderMapper orderMapper,
            PublicIdGenerator publicIdGenerator,
            AdminOperationLogService operationLogService) {
        this.invoiceMapper = invoiceMapper;
        this.orderMapper = orderMapper;
        this.publicIdGenerator = publicIdGenerator;
        this.operationLogService = operationLogService;
    }

    @Transactional
    public InvoiceRecordResponse create(
            UserPrincipal principal,
            ClientInvoiceRequest request,
            String idempotencyKey) {
        validateInvoiceFields(request);
        final String hash = hash(principal.userId(), idempotencyKey);
        final InvoiceRequestRecord existing = invoiceMapper.findByIdempotency(principal.userId(), hash);
        if (existing != null) {
            if (!existing.orderPublicId().equals(request.orderId())) {
                throw new BusinessException(BusinessCode.COMMON_IDEMPOTENCY_CONFLICT, "开票幂等键已用于其他订单");
            }
            return clientResponse(existing);
        }
        final RechargeOrderRecord order = orderMapper.findByPublicIdForUpdate(request.orderId());
        if (order == null || order.userId() != principal.userId()) {
            throw new BusinessException(BusinessCode.PAYMENT_ORDER_NOT_FOUND, "充值订单不存在");
        }
        if (order.status() != RechargeOrderStatus.CREDITED || order.invoiceIssued()) {
            throw new BusinessException(BusinessCode.PAYMENT_REFUND_NOT_ALLOWED, "当前订单不能申请开票");
        }
        if (invoiceMapper.findByOrderId(order.id()) != null) {
            throw new BusinessException(BusinessCode.COMMON_IDEMPOTENCY_CONFLICT, "该订单已经提交过开票申请");
        }
        final String publicId = publicIdGenerator.generate();
        final InvoiceRequestCreation creation = new InvoiceRequestCreation(
                publicId, principal.userId(), order.id(), request.invoiceType(), request.title().strip(),
                normalize(request.taxNumber()), request.email().strip(), order.amountFen(),
                InvoiceStatus.PENDING, hash);
        if (invoiceMapper.insert(creation) != 1) {
            throw new BusinessException(BusinessCode.COMMON_IDEMPOTENCY_CONFLICT, "开票申请已经存在");
        }
        return clientResponse(required(publicId));
    }

    public PageResult<AdminInvoiceRequestResponse> page(PaymentAdminPageQuery query) {
        final long total = invoiceMapper.count(query);
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        final List<AdminInvoiceRequestResponse> items = invoiceMapper.page(query).stream()
                .map(this::adminResponse)
                .toList();
        return PageResult.of(items, query.pageNo(), query.pageSize(), total);
    }

    public AdminInvoiceRequestResponse detail(String requestId) {
        return adminResponse(required(requestId));
    }

    @Transactional
    public AdminInvoiceRequestResponse accept(
            String requestId,
            AdminPrincipal principal,
            String ipAddress) {
        final InvoiceRequestRecord current = requiredForUpdate(requestId);
        if (current.status() != InvoiceStatus.PENDING || current.acceptedBy() != null) {
            throw new BusinessException(BusinessCode.COMMON_VERSION_CONFLICT, "开票申请已经受理或状态已变化");
        }
        if (invoiceMapper.accept(current.id(), current.version(), principal.administratorId(),
                OffsetDateTime.now(BUSINESS_ZONE)) != 1) {
            throw new BusinessException(BusinessCode.COMMON_VERSION_CONFLICT, "开票申请状态已经变化");
        }
        log(principal, AdminOperationEventType.INVOICE_REQUEST_ACCEPTED, requestId, ipAddress);
        return detail(requestId);
    }

    @Transactional
    public AdminInvoiceRequestResponse issue(
            String requestId,
            InvoiceIssueRequest request,
            AdminPrincipal principal,
            String ipAddress) {
        final InvoiceRequestRecord current = requiredForUpdate(requestId);
        if (current.status() != InvoiceStatus.PENDING || current.acceptedBy() == null) {
            throw new BusinessException(BusinessCode.INVOICE_ISSUE_EVIDENCE_REQUIRED, "开票申请需先受理并保持待开具状态");
        }
        final RechargeOrderRecord order = orderMapper.findByIdForUpdate(current.orderId());
        final InvoiceIssueCreation creation = issueCreation(
                current, request, principal, InvoiceIssueRecordType.ISSUE);
        if (invoiceMapper.insertIssueRecord(creation) != 1
                || invoiceMapper.updateStatus(current.id(), current.version(),
                InvoiceStatus.PENDING, InvoiceStatus.ISSUED) != 1
                || order == null
                || orderMapper.updateInvoiceIssued(order.id(), order.version(), true) != 1) {
            throw new IllegalStateException("发票开具证据写入失败");
        }
        log(principal, AdminOperationEventType.INVOICE_ISSUE_RECORDED, requestId, ipAddress);
        return detail(requestId);
    }

    @Transactional
    public AdminInvoiceRequestResponse reverse(
            String requestId,
            InvoiceIssueRequest request,
            AdminPrincipal principal,
            String ipAddress) {
        final InvoiceRequestRecord current = requiredForUpdate(requestId);
        if (current.status() != InvoiceStatus.ISSUED) {
            throw new BusinessException(BusinessCode.INVOICE_REVERSAL_REQUIRED, "只有已开具发票可以登记红冲");
        }
        final RechargeOrderRecord order = orderMapper.findByIdForUpdate(current.orderId());
        final InvoiceIssueCreation creation = issueCreation(
                current, request, principal, InvoiceIssueRecordType.REVERSAL);
        if (invoiceMapper.insertIssueRecord(creation) != 1
                || invoiceMapper.updateStatus(current.id(), current.version(),
                InvoiceStatus.ISSUED, InvoiceStatus.REVERSED) != 1
                || order == null
                || orderMapper.updateInvoiceIssued(order.id(), order.version(), false) != 1) {
            throw new IllegalStateException("发票红冲证据写入失败");
        }
        log(principal, AdminOperationEventType.INVOICE_REVERSAL_RECORDED, requestId, ipAddress);
        return detail(requestId);
    }

    private InvoiceIssueCreation issueCreation(
            InvoiceRequestRecord current,
            InvoiceIssueRequest request,
            AdminPrincipal principal,
            InvoiceIssueRecordType type) {
        return new InvoiceIssueCreation(
                publicIdGenerator.generate(), current.id(), type, request.invoiceNumber().strip(),
                request.fileResourceId(), principal.administratorId(),
                request.occurredAt() == null ? OffsetDateTime.now(BUSINESS_ZONE) : request.occurredAt());
    }

    private void validateInvoiceFields(ClientInvoiceRequest request) {
        if (request.invoiceType() == InvoiceType.ENTERPRISE && normalize(request.taxNumber()) == null) {
            throw new BusinessException(BusinessCode.INVOICE_ISSUE_EVIDENCE_REQUIRED, "企业发票必须填写税号");
        }
    }

    private InvoiceRequestRecord required(String publicId) {
        final InvoiceRequestRecord record = invoiceMapper.findByPublicId(publicId);
        if (record == null) {
            throw new BusinessException(BusinessCode.INVOICE_REQUEST_NOT_FOUND, "开票申请不存在");
        }
        return record;
    }

    private InvoiceRequestRecord requiredForUpdate(String publicId) {
        final InvoiceRequestRecord record = invoiceMapper.findByPublicIdForUpdate(publicId);
        if (record == null) {
            throw new BusinessException(BusinessCode.INVOICE_REQUEST_NOT_FOUND, "开票申请不存在");
        }
        return record;
    }

    private InvoiceRecordResponse clientResponse(InvoiceRequestRecord record) {
        return new InvoiceRecordResponse(
                record.publicId(), record.orderNumber(), record.status(),
                record.invoiceNumber(), record.issuedAt());
    }

    private AdminInvoiceRequestResponse adminResponse(InvoiceRequestRecord record) {
        return new AdminInvoiceRequestResponse(
                record.publicId(), record.userPublicId(), record.orderPublicId(), record.orderNumber(),
                Long.toString(record.invoiceableAmountFen()), record.invoiceType(), record.title(),
                record.taxNumber(), record.recipientEmail(), record.createdAt(), record.status(),
                record.invoiceNumber(), record.issuedAt(), record.reversalStatus(),
                record.acceptedAt(), Long.toString(record.version()));
    }

    private void log(
            AdminPrincipal principal,
            AdminOperationEventType event,
            String requestId,
            String ipAddress) {
        operationLogService.recordSuccess(
                principal.administratorId(), event, AdminResourceType.INVOICE_REQUEST,
                requestId, ipAddress);
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private String hash(long userId, String key) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(
                    (userId + ":" + key).getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("开票幂等摘要算法不可用", exception);
        }
    }
}
