package com.dongclaw.backend.module.ai.service.task.client.budget;

import com.dongclaw.backend.module.ai.model.task.client.ClientAiTaskRecord;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ClientTaskPointBudgetTest {

    @Test
    void shouldStopBeforePublishingChunkThatCrossesMaximumPoints() {
        final ClientTaskPointBudgetGuard guard = mock(ClientTaskPointBudgetGuard.class);
        final ClientAiTaskRecord task = task(2);
        when(guard.reserveTo(eq(7L), eq("task-1"), anyLong()))
                .thenAnswer(invocation -> new ClientTaskPointBudgetGuard.ReservationResult(
                        true, Math.max(20, invocation.getArgument(2, Long.class))));
        final ClientTaskPointBudget budget = ClientTaskPointBudget.open(
                guard, task, "s", "u", null, null);
        final List<String> published = new ArrayList<>();

        budget.accept("a".repeat(266), published::add);

        assertThatThrownBy(() -> budget.accept("b".repeat(266), published::add))
                .isInstanceOfSatisfying(
                        ClientTaskPointBudgetExceededException.class,
                        exception -> {
                            assertThat(exception.billablePoints()).isEqualTo(2);
                            assertThat(exception.estimatedOutputUnits()).isEqualTo(266);
                        });
        assertThat(published).containsExactly("a".repeat(266));
        verify(guard).reserveTo(7L, "task-1", 1L);
        verify(guard).reserveTo(7L, "task-1", 2L);
    }

    @Test
    void shouldStopBeforeProviderCallWhenInputAlreadyExceedsBudget() {
        final ClientTaskPointBudgetGuard guard = mock(ClientTaskPointBudgetGuard.class);
        final ClientAiTaskRecord task = task(1);

        assertThatThrownBy(() -> ClientTaskPointBudget.open(
                guard, task, "中".repeat(500), "内容", null, null))
                .isInstanceOfSatisfying(
                        ClientTaskPointBudgetExceededException.class,
                        exception -> assertThat(exception.billablePoints()).isZero());
    }

    private ClientAiTaskRecord task(long maximumPoints) {
        final ClientAiTaskRecord task = mock(ClientAiTaskRecord.class);
        when(task.userId()).thenReturn(7L);
        when(task.publicId()).thenReturn("task-1");
        when(task.basePoints()).thenReturn(0L);
        when(task.inputUnitsPerPoint()).thenReturn(1_333L);
        when(task.outputUnitsPerPoint()).thenReturn(266L);
        when(task.maximumSettledPoints()).thenReturn(maximumPoints);
        when(task.reservedPoints()).thenReturn(20L);
        return task;
    }
}
