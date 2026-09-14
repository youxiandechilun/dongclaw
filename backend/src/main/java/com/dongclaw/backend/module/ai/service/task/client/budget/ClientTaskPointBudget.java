package com.dongclaw.backend.module.ai.service.task.client.budget;

import com.dongclaw.backend.module.ai.model.task.client.ClientAiTaskRecord;

import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;

/** 单次文本调用的保守预算计数器；UTF-8 字节数作为 token 数上界估算。 */
public final class ClientTaskPointBudget {

    private final ClientTaskPointBudgetGuard guard;
    private final ClientAiTaskRecord task;
    private final long estimatedInputUnits;
    private long estimatedOutputUnits;
    private long billablePoints;
    private long reservedPoints;

    private ClientTaskPointBudget(
            ClientTaskPointBudgetGuard guard, ClientAiTaskRecord task,
            long estimatedInputUnits, long estimatedOutputUnits) {
        this.guard = guard;
        this.task = task;
        this.estimatedInputUnits = estimatedInputUnits;
        this.estimatedOutputUnits = estimatedOutputUnits;
        this.reservedPoints = task.reservedPoints();
    }

    static ClientTaskPointBudget open(
            ClientTaskPointBudgetGuard guard, ClientAiTaskRecord task,
            String systemInstruction, String userContent,
            Long priorInputUnits, Long priorOutputUnits) {
        final long inputUnits = Math.addExact(nullable(priorInputUnits),
                Math.addExact(utf8Length(systemInstruction), utf8Length(userContent)));
        final long outputUnits = nullable(priorOutputUnits);
        final ClientTaskPointBudget budget = new ClientTaskPointBudget(
                guard, task, inputUnits, outputUnits);
        final long initialPoints = budget.pointsFor(inputUnits, outputUnits);
        if (!budget.reserve(initialPoints)) {
            throw budget.exceeded(0);
        }
        budget.billablePoints = initialPoints;
        return budget;
    }

    public void accept(String chunk, Consumer<String> downstream) {
        if (chunk == null || chunk.isEmpty()) {
            return;
        }
        final long nextOutputUnits = Math.addExact(
                estimatedOutputUnits, utf8Length(chunk));
        final long nextPoints = pointsFor(estimatedInputUnits, nextOutputUnits);
        if (!reserve(nextPoints)) {
            throw exceeded(billablePoints);
        }
        estimatedOutputUnits = nextOutputUnits;
        billablePoints = nextPoints;
        downstream.accept(chunk);
    }

    public long estimatedInputUnits() {
        return estimatedInputUnits;
    }

    public long estimatedOutputUnits() {
        return estimatedOutputUnits;
    }

    public long billablePoints() {
        return billablePoints;
    }

    private boolean reserve(long targetPoints) {
        if (targetPoints > task.maximumSettledPoints()) {
            return false;
        }
        final ClientTaskPointBudgetGuard.ReservationResult result = guard.reserveTo(
                task.userId(), task.publicId(), targetPoints);
        reservedPoints = result.reservedPoints();
        return result.allowed();
    }

    private long pointsFor(long inputUnits, long outputUnits) {
        long points = task.basePoints();
        points = Math.addExact(points, unitPoints(inputUnits, task.inputUnitsPerPoint()));
        return Math.addExact(points, unitPoints(outputUnits, task.outputUnitsPerPoint()));
    }

    private long unitPoints(long units, Long unitsPerPoint) {
        if (units <= 0 || unitsPerPoint == null || unitsPerPoint <= 0) {
            return 0;
        }
        return 1 + (units - 1) / unitsPerPoint;
    }

    private ClientTaskPointBudgetExceededException exceeded(long points) {
        return new ClientTaskPointBudgetExceededException(
                Math.min(points, reservedPoints),
                estimatedInputUnits, estimatedOutputUnits);
    }

    private static long utf8Length(String value) {
        return value == null ? 0 : value.getBytes(StandardCharsets.UTF_8).length;
    }

    private static long nullable(Long value) {
        return value == null ? 0 : value;
    }
}
