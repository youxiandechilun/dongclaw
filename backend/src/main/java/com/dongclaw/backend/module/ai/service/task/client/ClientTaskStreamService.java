package com.dongclaw.backend.module.ai.service.task.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.concurrent.ConcurrentHashMap;

/** 保存并发布运行中任务的真实增量正文。 */
@Service
public class ClientTaskStreamService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ClientTaskStreamService.class);
    private static final Duration RETENTION = Duration.ofMinutes(10);
    private final ConcurrentHashMap<String, StreamState> states = new ConcurrentHashMap<>();

    public void begin(String taskId) {
        final StreamState state = states.computeIfAbsent(taskId, ignored -> new StreamState());
        state.begin();
        LOGGER.info("Client task stream opened taskId={}", taskId);
    }

    public void append(String taskId, String chunk) {
        if (chunk == null || chunk.isEmpty()) {
            return;
        }
        final StreamState state = states.computeIfAbsent(taskId, ignored -> new StreamState());
        if (state.append(chunk)) {
            LOGGER.info("Client task first stream chunk taskId={} chunkLength={}",
                    taskId, chunk.length());
        }
    }

    public Snapshot snapshot(String taskId) {
        final StreamState state = states.get(taskId);
        return state == null ? Snapshot.empty() : state.snapshot();
    }

    /** 注册时先同步发送一次快照，避免客户端在连接建立前漏掉正文。 */
    public Subscription subscribe(String taskId, EventListener listener) {
        final StreamState state = states.computeIfAbsent(taskId, ignored -> new StreamState());
        return state.subscribe(listener);
    }

    public void finish(String taskId) {
        final StreamState state = states.get(taskId);
        if (state != null) {
            state.finish();
            final Snapshot snapshot = state.snapshot();
            LOGGER.info("Client task stream closed taskId={} revision={} textLength={}",
                    taskId, snapshot.revision(), snapshot.text().length());
        }
    }

    @Scheduled(fixedDelay = 60_000)
    void purgeExpired() {
        final Instant cutoff = Instant.now().minus(RETENTION);
        states.entrySet().removeIf(entry -> entry.getValue().expiredBefore(cutoff));
    }

    public enum EventType {
        SNAPSHOT,
        DELTA,
        PROVIDER_FINISHED
    }

    public record StreamEvent(EventType type, String text, long revision) {
    }

    @FunctionalInterface
    public interface EventListener {
        boolean onEvent(StreamEvent event);
    }

    @FunctionalInterface
    public interface Subscription {
        void close();
    }

    public record Snapshot(String text, long revision, boolean finished) {

        static Snapshot empty() {
            return new Snapshot("", 0, false);
        }
    }

    private static final class StreamState {
        private final StringBuilder text = new StringBuilder();
        private final ArrayList<EventListener> listeners = new ArrayList<>();
        private long revision;
        private Instant finishedAt;

        synchronized void begin() {
            finishedAt = null;
            if (text.isEmpty() && revision == 0) {
                return;
            }
            text.setLength(0);
            revision++;
            publish(new StreamEvent(EventType.SNAPSHOT, "", revision));
        }

        synchronized boolean append(String chunk) {
            final boolean first = text.isEmpty();
            text.append(chunk);
            revision++;
            publish(new StreamEvent(EventType.DELTA, chunk, revision));
            return first;
        }

        synchronized Subscription subscribe(EventListener listener) {
            final StreamEvent initial = new StreamEvent(
                    EventType.SNAPSHOT, text.toString(), revision);
            if (!listener.onEvent(initial)) {
                return () -> { };
            }
            listeners.add(listener);
            return () -> remove(listener);
        }

        synchronized Snapshot snapshot() {
            return new Snapshot(text.toString(), revision, finishedAt != null);
        }

        synchronized void finish() {
            finishedAt = Instant.now();
            publish(new StreamEvent(EventType.PROVIDER_FINISHED, "", revision));
        }

        synchronized boolean expiredBefore(Instant cutoff) {
            return finishedAt != null && finishedAt.isBefore(cutoff) && listeners.isEmpty();
        }

        private synchronized void remove(EventListener listener) {
            listeners.remove(listener);
        }

        private void publish(StreamEvent event) {
            final ArrayList<EventListener> stale = new ArrayList<>();
            for (EventListener listener : new ArrayList<>(listeners)) {
                if (!listener.onEvent(event)) {
                    stale.add(listener);
                }
            }
            listeners.removeAll(stale);
        }
    }
}
