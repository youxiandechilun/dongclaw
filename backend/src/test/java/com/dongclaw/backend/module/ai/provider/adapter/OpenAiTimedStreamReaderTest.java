package com.dongclaw.backend.module.ai.provider.adapter;

import com.dongclaw.backend.module.ai.provider.AiProviderCommunicationException;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.PipedReader;
import java.io.PipedWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OpenAiTimedStreamReaderTest {

    @Test
    void consumesAllLinesBeforeDeadline() throws InterruptedException {
        final List<String> values = new ArrayList<>();

        OpenAiTimedStreamReader.consume(Stream.of("a", "b", "c"), values::add, 1_000);

        assertThat(values).containsExactly("a", "b", "c");
    }

    @Test
    void closesAStreamThatStopsProducingData() throws Exception {
        final AtomicBoolean closed = new AtomicBoolean();
        final PipedWriter writer = new PipedWriter();
        final BufferedReader reader = new BufferedReader(new PipedReader(writer));
        final Stream<String> stalled = reader.lines().onClose(() -> {
            closed.set(true);
            try {
                reader.close();
                writer.close();
            } catch (Exception ignored) {
                // 测试只关心流是否被主动关闭。
            }
        });

        assertThatThrownBy(() -> OpenAiTimedStreamReader.consume(
                stalled, ignored -> { }, 50))
                .isInstanceOf(AiProviderCommunicationException.class)
                .hasMessageContaining("没有返回新数据");
        assertThat(closed).isTrue();
    }
}
