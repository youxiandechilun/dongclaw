package com.dongclaw.backend.module.ai.service.task.client;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ClientTaskStreamServiceTest {

    private static final String TASK_ID = "01M0815WHQDXCZP4QVYQXFRGM9";

    @Test
    void shouldPublishInitialSnapshotAndEveryRealDelta() {
        final ClientTaskStreamService service = new ClientTaskStreamService();
        final List<ClientTaskStreamService.StreamEvent> events = new ArrayList<>();
        final ClientTaskStreamService.Subscription subscription = service.subscribe(
                TASK_ID, event -> {
                    events.add(event);
                    return true;
                });

        service.begin(TASK_ID);
        service.append(TASK_ID, "你");
        service.append(TASK_ID, "好");
        service.finish(TASK_ID);

        assertThat(events).extracting(ClientTaskStreamService.StreamEvent::type)
                .containsExactly(
                        ClientTaskStreamService.EventType.SNAPSHOT,
                        ClientTaskStreamService.EventType.DELTA,
                        ClientTaskStreamService.EventType.DELTA,
                        ClientTaskStreamService.EventType.PROVIDER_FINISHED);
        assertThat(events).extracting(ClientTaskStreamService.StreamEvent::text)
                .containsExactly("", "你", "好", "");
        assertThat(events).extracting(ClientTaskStreamService.StreamEvent::revision)
                .containsExactly(0L, 1L, 2L, 2L);
        assertThat(service.snapshot(TASK_ID))
                .isEqualTo(new ClientTaskStreamService.Snapshot("你好", 2, true));

        subscription.close();
        service.append(TASK_ID, "！");
        assertThat(events).hasSize(4);
    }

    @Test
    void shouldResetTextWithMonotonicRevisionForAnotherProviderAttempt() {
        final ClientTaskStreamService service = new ClientTaskStreamService();
        final List<ClientTaskStreamService.StreamEvent> events = new ArrayList<>();
        service.begin(TASK_ID);
        service.append(TASK_ID, "失败草稿");
        service.subscribe(TASK_ID, event -> {
            events.add(event);
            return true;
        });

        service.begin(TASK_ID);
        service.append(TASK_ID, "新回复");

        assertThat(events).extracting(ClientTaskStreamService.StreamEvent::type)
                .containsExactly(
                        ClientTaskStreamService.EventType.SNAPSHOT,
                        ClientTaskStreamService.EventType.SNAPSHOT,
                        ClientTaskStreamService.EventType.DELTA);
        assertThat(events).extracting(ClientTaskStreamService.StreamEvent::revision)
                .containsExactly(1L, 2L, 3L);
        assertThat(service.snapshot(TASK_ID).text()).isEqualTo("新回复");
    }
}
