package com.dongclaw.backend.module.ai.service.web;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WebSearchClientTest {

    @Test
    void shouldParseBingAndDuckDuckGoSources() {
        assertThat(WebSearchClient.parseBing("""
                <li class="b_algo"><h2><a href="https://example.com/a">标题 A</a></h2>
                <div class="b_caption"><p>实时摘要 A</p></div></li>
                """)).singleElement().satisfies(source -> {
            assertThat(source.title()).isEqualTo("标题 A");
            assertThat(source.url()).isEqualTo("https://example.com/a");
            assertThat(source.content()).isEqualTo("实时摘要 A");
        });

        assertThat(WebSearchClient.parseDuckDuckGo("""
                <div class="result"><a class="result__a" href="https://example.com/b">标题 B</a>
                <div class="result__snippet">实时摘要 B</div></div>
                """)).singleElement().satisfies(source ->
                assertThat(source.url()).isEqualTo("https://example.com/b"));
    }

    @Test
    void shouldRejectLocalAndPrivateAddresses() {
        final PublicWebAddressPolicy policy = new PublicWebAddressPolicy();
        assertThatThrownBy(() -> policy.requirePublic("http://127.0.0.1/admin"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> policy.requirePublic("http://169.254.169.254/latest/meta-data"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> policy.requirePublic("file:///C:/secret.txt"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
