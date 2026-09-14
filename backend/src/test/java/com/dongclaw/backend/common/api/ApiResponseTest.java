package com.dongclaw.backend.common.api;

import com.dongclaw.backend.common.error.BusinessCode;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class ApiResponseTest {

    @Test
    void shouldCreateCompleteSuccessResponse() {
        final ApiResponse<String> response = ApiResponse.success("payload");

        assertThat(response.code()).isEqualTo(BusinessCode.COMMON_SUCCESS);
        assertThat(response.message()).isEqualTo("请求成功");
        assertThat(response.data()).isEqualTo("payload");
        assertThat(response.errors()).isEmpty();
        assertThat(response.requestId()).isNotBlank();
        assertThat(response.timestamp()).matches(".*\\.\\d{3}[+-]\\d{2}:\\d{2}$");
        assertThat(OffsetDateTime.parse(response.timestamp()).getOffset()).isNotNull();
    }
}
