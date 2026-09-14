package com.dongclaw.backend.module.message.provider;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AliyunSmsClientTest {

    private final AliyunSmsClient client = new AliyunSmsClient(new ObjectMapper());

    @Test
    void shouldUseAliyunRfc3986EncodingAndHmacSha1Signature() {
        assertThat(client.percentEncode("a b+c*~:/"))
                .isEqualTo("a%20b%2Bc%2A~%3A%2F");
        assertThat(client.sign(
                "POST&%2F&AccessKeyId%3Dtestid%26Action%3DSendSms",
                "testsecret".toCharArray()))
                .isEqualTo("1iQ/6xZml5Xzm6HIlsukmSwKSHs=");
    }
}
