package com.dongclaw.backend.common.error;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.assertj.core.api.Assertions.assertThat;

class BusinessCodeTest {

    @Test
    void shouldMapContractCodesToHttpStatuses() {
        assertThat(BusinessCode.httpStatus(BusinessCode.COMMON_VALIDATION_FAILED))
                .isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(BusinessCode.httpStatus(BusinessCode.COMMON_RESOURCE_NOT_FOUND))
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(BusinessCode.httpStatus(BusinessCode.COMMON_VERSION_CONFLICT))
                .isEqualTo(HttpStatus.CONFLICT);
        assertThat(BusinessCode.httpStatus(BusinessCode.AUTH_REQUIRED))
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(BusinessCode.httpStatus(BusinessCode.AUTH_FORBIDDEN))
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(BusinessCode.httpStatus(BusinessCode.SYSTEM_INTERNAL_ERROR))
                .isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(BusinessCode.httpStatus(BusinessCode.SYSTEM_RATE_LIMITED))
                .isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
    }
}
