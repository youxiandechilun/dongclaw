package com.dongclaw.backend.module.ai.service.task.client;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ClientVideoDurationParserTest {

    @Test
    void shouldUnderstandChineseAndCommandDurations() {
        assertThat(ClientVideoDurationParser.requestedSeconds("帮我生成一个40秒视频"))
                .isEqualTo(40);
        assertThat(ClientVideoDurationParser.requestedSeconds("竖屏短片 15s"))
                .isEqualTo(15);
        assertThat(ClientVideoDurationParser.requestedSeconds("生成视频 --duration 60"))
                .isEqualTo(60);
    }

    @Test
    void shouldUseSafeFiveSecondDefaultAndMinimum() {
        assertThat(ClientVideoDurationParser.requestedSeconds("生成一段视频")).isEqualTo(5);
        assertThat(ClientVideoDurationParser.requestedSeconds("生成 2 秒视频")).isEqualTo(5);
    }
}
