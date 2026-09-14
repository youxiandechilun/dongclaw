package com.dongclaw.backend.module.message.controller;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.error.GlobalExceptionHandler;
import com.dongclaw.backend.common.web.RequestIdFilter;
import com.dongclaw.backend.module.message.model.response.SendVerificationCodeResponse;
import com.dongclaw.backend.module.message.service.VerificationCodeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.OffsetDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class VerificationCodeControllerTest {

    @Mock
    private VerificationCodeService verificationCodeService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(
                        new VerificationCodeController(verificationCodeService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .addFilters(new RequestIdFilter())
                .build();
    }

    @Test
    void shouldReturnClientContractWhenProviderAcceptsSend() throws Exception {
        when(verificationCodeService.send(any(), anyString())).thenReturn(
                new SendVerificationCodeResponse(
                        "138****8000",
                        60,
                        OffsetDateTime.parse("2026-08-15T21:05:00+08:00")));

        mockMvc.perform(post("/api/client/v1/auth/verification-codes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("COMMON_SUCCESS"))
                .andExpect(jsonPath("$.data.maskedPhoneNumber").value("138****8000"))
                .andExpect(jsonPath("$.data.resendAfterSeconds").value(60));
    }

    @Test
    void shouldExposeProviderFailureWithoutFalseSuccess() throws Exception {
        when(verificationCodeService.send(any(), anyString())).thenThrow(
                new BusinessException(
                        BusinessCode.MESSAGE_PROVIDER_UNAVAILABLE,
                        "短信供应商未受理本次发送，请稍后重试"));

        mockMvc.perform(post("/api/client/v1/auth/verification-codes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("MESSAGE_PROVIDER_UNAVAILABLE"));
    }

    @Test
    void shouldRejectInvalidPhoneBeforeSending() throws Exception {
        mockMvc.perform(post("/api/client/v1/auth/verification-codes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"phoneNumber":"123","purpose":"LOGIN"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_VALIDATION_FAILED"));
    }

    private String validBody() {
        return """
                {"phoneNumber":"13800138000","purpose":"LOGIN"}
                """;
    }
}
