package com.dongclaw.backend.module.message.controller;

import com.dongclaw.backend.common.error.GlobalExceptionHandler;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.common.web.RequestIdFilter;
import com.dongclaw.backend.module.message.service.MessageConfigurationService;
import com.dongclaw.backend.module.message.service.MessageQueryService;
import com.dongclaw.backend.module.message.service.MessageTestSendService;
import com.dongclaw.backend.module.message.service.MessageValidationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.OffsetDateTime;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class MessageConfigurationControllerTest {

    private static final String CONFIGURATION_ID = "01K00000000000000000000000";
    private static final String CREDENTIAL_ID = "01K00000000000000000000001";
    private static final String CREATE_BODY = """
            {
              "providerCode": "ALIYUN_SMS",
              "accessKeyId": "access-key-id",
              "credentialId": "%s",
              "smsSignature": "dongclaw",
              "loginTemplateCode": "SMS_LOGIN",
              "bindPhoneTemplateCode": "SMS_BIND",
              "securityAlertTemplateCode": "SMS_SECURITY",
              "testPhoneNumber": "13900009001",
              "unitCostMicrosYuan": 45000,
              "verificationPolicy": {
                "codeLength": 6,
                "expiresSeconds": 300,
                "resendAfterSeconds": 60,
                "phoneHourlyLimit": 5,
                "phoneDailyLimit": 20,
                "ipHourlyLimit": 20,
                "ipDailyLimit": 100,
                "maxFailures": 5,
                "lockSeconds": 900
              }
            }
            """.formatted(CREDENTIAL_ID);
    private static final String UPDATE_BODY = CREATE_BODY
            .replace("              \"providerCode\": \"ALIYUN_SMS\",\n", "")
            .replaceFirst("\\s*}\\s*$", ",\n  \"version\": \"0\"\n}");

    @Mock
    private MessageQueryService messageQueryService;
    @Mock
    private MessageConfigurationService messageConfigurationService;
    @Mock
    private MessageValidationService messageValidationService;
    @Mock
    private MessageTestSendService messageTestSendService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new MessageConfigurationController(
                        messageQueryService,
                        messageConfigurationService,
                        messageValidationService,
                        messageTestSendService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .addFilters(new RequestIdFilter())
                .build();
    }

    @Test
    void shouldExposeAllConfigurationOperations() throws Exception {
        mockMvc.perform(get("/api/admin/v1/message-provider-configurations")
                        .queryParam("pageNo", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("COMMON_SUCCESS"));

        bindAdministrator();
        mockMvc.perform(post("/api/admin/v1/message-provider-configurations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CREATE_BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("COMMON_SUCCESS"));

        mockMvc.perform(get("/api/admin/v1/message-provider-configurations/{id}", CONFIGURATION_ID))
                .andExpect(status().isOk());

        bindAdministrator();
        mockMvc.perform(patch("/api/admin/v1/message-provider-configurations/{id}", CONFIGURATION_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(UPDATE_BODY))
                .andExpect(status().isOk());

        performAdminPost("/api/admin/v1/message-provider-configurations/{id}/validate");
        performAdminPost("/api/admin/v1/message-provider-configurations/{id}/publish");
        performAdminPost("/api/admin/v1/message-provider-configurations/{id}/disable");

        bindAdministrator();
        mockMvc.perform(post(
                        "/api/admin/v1/message-provider-configurations/{id}/test-sends",
                        CONFIGURATION_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "phoneNumber": "13900009001",
                                  "templatePurpose": "LOGIN_VERIFICATION"
                                }
                                """))
                .andExpect(status().isOk());
    }

    @Test
    void shouldRejectIncompleteConfiguration() throws Exception {
        mockMvc.perform(post("/api/admin/v1/message-provider-configurations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_VALIDATION_FAILED"));
    }

    private void performAdminPost(String path) throws Exception {
        bindAdministrator();
        mockMvc.perform(post(path, CONFIGURATION_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("COMMON_SUCCESS"));
    }

    private void bindAdministrator() {
        RequestContext.bindAdministrator(new AdminPrincipal(
                1,
                1,
                "01K00000000000000000000002",
                "测试管理员",
                "controller-test-token",
                OffsetDateTime.now().plusMinutes(5)));
    }
}
