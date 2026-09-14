package com.dongclaw.backend.module.payment.service.query;

import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.service.AdminOperationLogService;
import com.dongclaw.backend.module.payment.mapper.PaymentQueryMapper;
import com.dongclaw.backend.module.payment.model.callback.ProviderCallbackResult;
import com.dongclaw.backend.module.payment.model.configuration.PaymentChannelCode;
import com.dongclaw.backend.module.payment.model.request.PaymentAdminPageQuery;
import com.dongclaw.backend.module.payment.model.response.admin.AdminPaymentCallbackResponse;
import com.dongclaw.backend.module.payment.model.response.admin.AdminPaymentChannelResponse;
import com.dongclaw.backend.module.payment.model.response.admin.AdminRechargeOrderResponse;
import com.dongclaw.backend.module.payment.service.PaymentCallbackService;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class PaymentQueryService {

    private final PaymentQueryMapper queryMapper;
    private final PaymentCallbackService callbackService;
    private final AdminOperationLogService operationLogService;

    public PaymentQueryService(
            PaymentQueryMapper queryMapper,
            PaymentCallbackService callbackService,
            AdminOperationLogService operationLogService) {
        this.queryMapper = queryMapper;
        this.callbackService = callbackService;
        this.operationLogService = operationLogService;
    }

    public PageResult<AdminPaymentChannelResponse> channels(PaymentAdminPageQuery query) {
        final long total = queryMapper.countChannels();
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        return PageResult.of(queryMapper.pageChannels(query.pageSize(), query.offset()),
                query.pageNo(), query.pageSize(), total);
    }

    public AdminPaymentChannelResponse channel(PaymentChannelCode channelCode) {
        final AdminPaymentChannelResponse channel = queryMapper.findChannel(channelCode);
        if (channel == null) {
            throw new BusinessException(BusinessCode.PAYMENT_CHANNEL_NOT_FOUND, "支付渠道不存在");
        }
        return channel;
    }

    public PageResult<AdminRechargeOrderResponse> orders(PaymentAdminPageQuery query) {
        final long total = queryMapper.countOrders(query);
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        return PageResult.of(queryMapper.pageOrders(query), query.pageNo(), query.pageSize(), total);
    }

    public AdminRechargeOrderResponse order(String orderId) {
        final AdminRechargeOrderResponse order = queryMapper.findOrder(orderId);
        if (order == null) {
            throw new BusinessException(BusinessCode.PAYMENT_ORDER_NOT_FOUND, "充值订单不存在");
        }
        return order;
    }

    public PageResult<AdminRechargeOrderResponse> userOrders(
            String userId,
            PaymentAdminPageQuery query) {
        final long total = queryMapper.countOrdersByUser(userId);
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        final List<AdminRechargeOrderResponse> items = queryMapper.pageOrdersByUser(
                userId, query.pageSize(), query.offset());
        return PageResult.of(items, query.pageNo(), query.pageSize(), total);
    }

    public PageResult<AdminPaymentCallbackResponse> callbacks(PaymentAdminPageQuery query) {
        final long total = queryMapper.countCallbacks(query);
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        return PageResult.of(queryMapper.pageCallbacks(query), query.pageNo(), query.pageSize(), total);
    }

    public AdminPaymentCallbackResponse callback(String callbackId) {
        final AdminPaymentCallbackResponse callback = queryMapper.findCallback(callbackId);
        if (callback == null) {
            throw new BusinessException(BusinessCode.PAYMENT_CALLBACK_INVALID, "支付回调记录不存在");
        }
        return callback;
    }

    public AdminPaymentCallbackResponse reprocess(
            String callbackId,
            AdminPrincipal principal,
            String ipAddress) {
        final ProviderCallbackResult result = callbackService.reprocess(callbackId);
        if (!result.success()) {
            throw new BusinessException(BusinessCode.PAYMENT_CALLBACK_INVALID, result.message());
        }
        operationLogService.recordSuccess(
                principal.administratorId(), AdminOperationEventType.PAYMENT_CALLBACK_REPROCESSED,
                AdminResourceType.PAYMENT_CALLBACK, callbackId, ipAddress);
        return callback(callbackId);
    }
}
