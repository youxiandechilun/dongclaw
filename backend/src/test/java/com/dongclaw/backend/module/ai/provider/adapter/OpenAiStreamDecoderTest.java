package com.dongclaw.backend.module.ai.provider.adapter;

import com.dongclaw.backend.module.ai.provider.AiProviderResponseException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OpenAiStreamDecoderTest {

    @Test
    void shouldIgnoreReasoningAndStreamOnlyFinalContentWithUsageOnlyChunk() {
        final OpenAiStreamDecoder decoder = new OpenAiStreamDecoder(
                new ObjectMapper(), null);
        final List<String> chunks = new ArrayList<>();

        decoder.accept("data: {\"id\":\"request-1\",\"choices\":[{\"delta\":{"
                + "\"reasoning_content\":\"内部推理\"}}]}", chunks::add);
        decoder.accept("data: {\"id\":\"request-1\",\"choices\":[{\"delta\":{"
                + "\"content\":\"真实\"}}]}", chunks::add);
        decoder.accept("data: {\"id\":\"request-1\",\"choices\":[{\"delta\":{"
                + "\"content\":\"正文\"},\"finish_reason\":\"stop\"}]}", chunks::add);
        decoder.accept("data: {\"id\":\"request-1\",\"choices\":[],\"usage\":{"
                + "\"prompt_tokens\":12,\"completion_tokens\":8}}", chunks::add);

        final OpenAiStreamDecoder.Decoded result = decoder.finish();
        assertThat(chunks).containsExactly("真实", "正文");
        assertThat(result.text()).isEqualTo("真实正文");
        assertThat(result.usage().inputUnits()).isEqualTo(12);
        assertThat(result.usage().outputUnits()).isEqualTo(8);
    }

    @Test
    void shouldRejectReasoningOnlyAndIncompleteStreamsAsRetryable() {
        final OpenAiStreamDecoder reasoning = new OpenAiStreamDecoder(
                new ObjectMapper(), "request-2");
        reasoning.accept("data: {\"choices\":[{\"delta\":{"
                + "\"reasoning_content\":\"只有推理\"},\"finish_reason\":\"length\"}]}",
                ignored -> { });

        assertThatThrownBy(reasoning::finish)
                .isInstanceOfSatisfying(AiProviderResponseException.class, exception -> {
                    assertThat(exception.resultCode()).isEqualTo(
                            "OPENAI_GENERATION_REASONING_ONLY");
                    assertThat(exception.retryable()).isTrue();
                });

        final OpenAiStreamDecoder incomplete = new OpenAiStreamDecoder(
                new ObjectMapper(), "request-3");
        incomplete.accept("data: {\"choices\":[{\"delta\":{"
                + "\"content\":\"未完成正文\"}}]}", ignored -> { });
        assertThatThrownBy(incomplete::finish)
                .isInstanceOfSatisfying(AiProviderResponseException.class, exception -> {
                    assertThat(exception.resultCode()).isEqualTo(
                            "OPENAI_GENERATION_STREAM_INCOMPLETE");
                    assertThat(exception.retryable()).isTrue();
                });
    }
}
