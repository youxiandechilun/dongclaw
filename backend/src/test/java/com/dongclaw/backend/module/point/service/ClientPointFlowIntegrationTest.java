package com.dongclaw.backend.module.point.service;

import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.module.point.mapper.PointAccountMapper;
import com.dongclaw.backend.module.point.mapper.PointTransactionMapper;
import com.dongclaw.backend.module.point.model.enums.PointTransactionSource;
import com.dongclaw.backend.module.point.model.enums.PointTransactionType;
import com.dongclaw.backend.module.point.model.record.PointAccountCreation;
import com.dongclaw.backend.module.point.model.record.PointAccountRecord;
import com.dongclaw.backend.module.point.model.record.PointTransactionCreation;
import com.dongclaw.backend.module.point.model.request.ClientPointFlowQuery;
import com.dongclaw.backend.module.point.model.response.ClientPointFlowType;
import com.dongclaw.backend.module.user.mapper.AdminUserMapper;
import com.dongclaw.backend.module.user.model.enums.UserStatus;
import com.dongclaw.backend.module.user.model.record.AdminUserSummaryRecord;
import com.dongclaw.backend.module.user.model.record.UserCreation;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class ClientPointFlowIntegrationTest {

    @Autowired private AdminUserMapper userMapper;
    @Autowired private PointAccountMapper accountMapper;
    @Autowired private PointTransactionMapper transactionMapper;
    @Autowired private ClientPointService pointService;

    private final PublicIdGenerator idGenerator = new PublicIdGenerator();

    @Test
    void shouldGrantDevelopmentPointsOnlyWhenAccountIsFirstCreated() {
        final AdminUserSummaryRecord user = createUserWithPoints(1_000);

        assertThat(accountMapper.ensureDevelopmentAccount(
                new PointAccountCreation(user.id(), 100_000, 0))).isEqualTo(1);

        final PointAccountRecord account = accountMapper.findByUserId(user.id());
        assertThat(account.availablePoints()).isEqualTo(1_000);
        assertThat(account.frozenPoints()).isZero();
    }

    @Test
    void shouldExposeOnlyActualSettlementAndExcludeReservationsFromConsumption() {
        final AdminUserSummaryRecord user = createUserWithPoints(1_000);
        PointAccountRecord account = accountMapper.findByUserId(user.id());

        assertThat(accountMapper.reserveTaskPoints(account.id(), account.version(), 500)).isEqualTo(1);
        insert(account.id(), PointTransactionType.TASK_RESERVATION, -500, 500,
                "TASK_RESERVATION:test", "AI 任务积分预留");

        account = accountMapper.findByUserId(user.id());
        assertThat(accountMapper.settleTaskPoints(account.id(), account.version(), 500, 7, 493))
                .isEqualTo(1);
        insert(account.id(), PointTransactionType.TASK_SETTLEMENT, -7, 993,
                "TASK_SETTLEMENT:test", "AI 任务成功结算");

        account = accountMapper.findByUserId(user.id());
        assertThat(accountMapper.reserveTaskPoints(account.id(), account.version(), 50)).isEqualTo(1);
        insert(account.id(), PointTransactionType.TASK_RESERVATION, -50, 943,
                "TASK_RESERVATION:cancelled", "AI 任务积分预留");
        account = accountMapper.findByUserId(user.id());
        assertThat(accountMapper.releaseTaskPoints(account.id(), account.version(), 50)).isEqualTo(1);
        insert(account.id(), PointTransactionType.TASK_REFUND, 50, 993,
                "TASK_CANCEL_RELEASE:cancelled", "取消任务释放预留积分");
        insert(account.id(), PointTransactionType.TASK_REFUND, 300, 993,
                "ASSISTANT_WIZARD_RESERVE_ADJ:test", "创建向导预留额度调整");

        final var overview = pointService.overview(user.id());
        assertThat(overview.balance().availablePoints()).isEqualTo("993");
        assertThat(overview.balance().consumedPoints()).isEqualTo("7");
        assertThat(overview.monthlyConsumedPoints()).isEqualTo("7");

        final var flows = pointService.flows(new ClientPointFlowQuery(
                1, 20, null, null, null, user.id()));
        assertThat(flows.total()).isEqualTo("1");
        assertThat(flows.items()).singleElement().satisfies(flow -> {
            assertThat(flow.type()).isEqualTo(ClientPointFlowType.CONSUME);
            assertThat(flow.changedPoints()).isEqualTo("-7");
            assertThat(flow.balanceAfter()).isEqualTo("993");
            assertThat(flow.description()).isEqualTo("AI 任务成功结算");
        });

        final var consumeFlows = pointService.flows(new ClientPointFlowQuery(
                1, 20, ClientPointFlowType.CONSUME, null, null, user.id()));
        assertThat(consumeFlows.total()).isEqualTo("1");
    }

    @Test
    void shouldAllowOnlyTwentyPointsOfSharedCredit() {
        final AdminUserSummaryRecord user = createUserWithPoints(0);
        PointAccountRecord account = accountMapper.findByUserId(user.id());

        assertThat(accountMapper.reserveTaskPoints(account.id(), account.version(), 20))
                .isEqualTo(1);
        account = accountMapper.findByUserId(user.id());
        assertThat(account.availablePoints()).isEqualTo(-20);
        assertThat(account.frozenPoints()).isEqualTo(20);

        assertThat(accountMapper.reserveTaskPoints(account.id(), account.version(), 1))
                .isZero();
        assertThat(accountMapper.updateAvailablePoints(account.id(), account.version(), -1))
                .isZero();
    }

    @Test
    void shouldSettleBeyondInitialReservationWithoutCrossingCreditFloor() {
        final AdminUserSummaryRecord user = createUserWithPoints(10);
        PointAccountRecord account = accountMapper.findByUserId(user.id());

        assertThat(accountMapper.reserveTaskPoints(account.id(), account.version(), 5))
                .isEqualTo(1);
        account = accountMapper.findByUserId(user.id());
        assertThat(accountMapper.settleTaskPoints(
                account.id(), account.version(), 5, 25, -20)).isEqualTo(1);

        account = accountMapper.findByUserId(user.id());
        assertThat(account.availablePoints()).isEqualTo(-15);
        assertThat(account.frozenPoints()).isZero();
        assertThat(accountMapper.updateAvailablePoints(account.id(), account.version(), -6))
                .isZero();
    }

    private AdminUserSummaryRecord createUserWithPoints(long points) {
        final String publicId = idGenerator.generate();
        assertThat(userMapper.insert(new UserCreation(
                publicId, "client-points-" + publicId + "@example.com", null,
                "$2a$12$client.point.flow.integration.hash", UserStatus.ACTIVE)))
                .isEqualTo(1);
        final AdminUserSummaryRecord user = userMapper.findSummaryByPublicId(publicId);
        assertThat(accountMapper.insert(new PointAccountCreation(user.id(), points, 0)))
                .isEqualTo(1);
        return user;
    }

    private void insert(
            long accountId, PointTransactionType type, long delta,
            long balanceAfter, String reference, String description) {
        assertThat(transactionMapper.insert(new PointTransactionCreation(
                idGenerator.generate(), accountId, type, delta, balanceAfter,
                reference, description, PointTransactionSource.TASK,
                null, null, null, "client-point-flow-test")))
                .isEqualTo(1);
    }
}
