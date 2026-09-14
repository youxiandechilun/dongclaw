package com.dongclaw.backend.module.ai.service.task.client.budget;

/** 表示任务已经触及账户信用下限或积分规则上限，调用方应立即取消上游生成。 */
public final class ClientTaskPointBudgetExceededException extends RuntimeException {

    private final long billablePoints;
    private final long estimatedInputUnits;
    private final long estimatedOutputUnits;

    public ClientTaskPointBudgetExceededException(
            long billablePoints, long estimatedInputUnits, long estimatedOutputUnits) {
        super("可用积分已达到最低额度，生成已停止");
        this.billablePoints = billablePoints;
        this.estimatedInputUnits = estimatedInputUnits;
        this.estimatedOutputUnits = estimatedOutputUnits;
    }

    public long billablePoints() {
        return billablePoints;
    }

    public long estimatedInputUnits() {
        return estimatedInputUnits;
    }

    public long estimatedOutputUnits() {
        return estimatedOutputUnits;
    }
}
