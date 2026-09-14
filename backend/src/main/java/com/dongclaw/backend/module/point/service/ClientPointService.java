package com.dongclaw.backend.module.point.service;

import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.module.point.mapper.ClientPointMapper;
import com.dongclaw.backend.module.point.model.enums.PointTransactionType;
import com.dongclaw.backend.module.point.model.record.ClientPointFlowRecord;
import com.dongclaw.backend.module.point.model.record.ClientPointSummaryRecord;
import com.dongclaw.backend.module.point.model.request.ClientPointFlowQuery;
import com.dongclaw.backend.module.point.model.response.ClientPointFlowResponse;
import com.dongclaw.backend.module.point.model.response.ClientPointFlowType;
import com.dongclaw.backend.module.point.model.response.PointsBalanceResponse;
import com.dongclaw.backend.module.point.model.response.PointsOverviewResponse;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ClientPointService {

    private final ClientPointMapper pointMapper;

    public ClientPointService(ClientPointMapper pointMapper) {
        this.pointMapper = pointMapper;
    }

    public PointsBalanceResponse balance(long userId) {
        return balance(required(userId));
    }

    public PointsOverviewResponse overview(long userId) {
        final ClientPointSummaryRecord summary = required(userId);
        final long average = summary.monthlyTaskCount() == 0
                ? 0
                : summary.monthlyConsumedPoints() / summary.monthlyTaskCount();
        return new PointsOverviewResponse(
                balance(summary), Long.toString(summary.monthlyConsumedPoints()),
                Long.toString(summary.monthlyTaskCount()), Long.toString(average));
    }

    public PageResult<ClientPointFlowResponse> flows(ClientPointFlowQuery query) {
        final long total = pointMapper.countFlows(query);
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        final List<ClientPointFlowResponse> items = pointMapper.pageFlows(query).stream()
                .map(this::flow)
                .toList();
        return PageResult.of(items, query.pageNo(), query.pageSize(), total);
    }

    private ClientPointSummaryRecord required(long userId) {
        final ClientPointSummaryRecord summary = pointMapper.summary(userId);
        if (summary == null) {
            throw new IllegalStateException("当前用户积分账户不存在");
        }
        return summary;
    }

    private PointsBalanceResponse balance(ClientPointSummaryRecord summary) {
        return new PointsBalanceResponse(
                Long.toString(summary.availablePoints()), Long.toString(summary.rechargedPoints()),
                Long.toString(summary.grantedPoints()), Long.toString(summary.consumedPoints()));
    }

    private ClientPointFlowResponse flow(ClientPointFlowRecord record) {
        return new ClientPointFlowResponse(
                record.publicId(), flowType(record), record.description(),
                Long.toString(record.pointsDelta()), Long.toString(record.balanceAfter()),
                record.orderNumber(), null, null, record.createdAt());
    }

    private ClientPointFlowType flowType(ClientPointFlowRecord record) {
        if (record.transactionType() == PointTransactionType.RECHARGE) {
            return ClientPointFlowType.RECHARGE;
        }
        if (record.transactionType() == PointTransactionType.TASK_REFUND
                || record.transactionType() == PointTransactionType.RECHARGE_REFUND) {
            return ClientPointFlowType.REFUND;
        }
        return record.pointsDelta() < 0 ? ClientPointFlowType.CONSUME : ClientPointFlowType.GRANT;
    }
}
