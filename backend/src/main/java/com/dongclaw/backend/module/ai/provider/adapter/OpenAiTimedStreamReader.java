package com.dongclaw.backend.module.ai.provider.adapter;

import com.dongclaw.backend.module.ai.provider.AiProviderCommunicationException;

import java.io.UncheckedIOException;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Consumer;
import java.util.stream.Stream;

/** 为流式响应同时施加总时限和无数据空闲时限。 */
final class OpenAiTimedStreamReader {

    private static final long MAXIMUM_IDLE_MILLIS = 30_000;

    private OpenAiTimedStreamReader() {
    }

    static void consume(
            Stream<String> lines, Consumer<String> lineConsumer,
            int requestTimeoutMs) throws InterruptedException {
        final long startedNanos = System.nanoTime();
        final long totalNanos = Duration.ofMillis(requestTimeoutMs).toNanos();
        final long idleNanos = Duration.ofMillis(
                Math.min(MAXIMUM_IDLE_MILLIS, requestTimeoutMs)).toNanos();
        final AtomicLong lastActivityNanos = new AtomicLong(startedNanos);
        final AtomicBoolean processing = new AtomicBoolean();
        final AtomicBoolean completed = new AtomicBoolean();
        final AtomicBoolean timedOut = new AtomicBoolean();
        final Thread watchdog = Thread.ofVirtual().name("openai-stream-watchdog").start(() -> {
            watch(lines, startedNanos, totalNanos, idleNanos,
                    lastActivityNanos, processing, completed, timedOut);
        });
        try (lines) {
            lines.forEach(line -> {
                processing.set(true);
                lastActivityNanos.set(System.nanoTime());
                try {
                    lineConsumer.accept(line);
                } finally {
                    lastActivityNanos.set(System.nanoTime());
                    processing.set(false);
                }
            });
        } catch (UncheckedIOException exception) {
            if (!timedOut.get()) {
                throw new AiProviderCommunicationException(
                        "AI 服务流式连接在读取过程中中断", exception.getCause());
            }
        } finally {
            completed.set(true);
            watchdog.interrupt();
        }
        if (timedOut.get()) {
            final long now = System.nanoTime();
            final boolean idle = now - lastActivityNanos.get() >= idleNanos;
            throw new AiProviderCommunicationException(
                    idle ? "AI 服务流式响应超过 30 秒没有返回新数据"
                            : "AI 服务流式响应超过请求总时限");
        }
    }

    private static void watch(
            Stream<String> lines, long startedNanos, long totalNanos, long idleNanos,
            AtomicLong lastActivityNanos, AtomicBoolean processing,
            AtomicBoolean completed, AtomicBoolean timedOut) {
        while (!completed.get()) {
            if (processing.get()) {
                LockSupport.parkNanos(Duration.ofMillis(10).toNanos());
                continue;
            }
            final long now = System.nanoTime();
            final long remaining = Math.min(
                    totalNanos - (now - startedNanos),
                    idleNanos - (now - lastActivityNanos.get()));
            if (remaining <= 0) {
                timedOut.set(true);
                lines.close();
                return;
            }
            LockSupport.parkNanos(Math.min(remaining, Duration.ofMillis(100).toNanos()));
        }
    }
}
