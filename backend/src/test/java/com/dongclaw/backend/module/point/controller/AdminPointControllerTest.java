package com.dongclaw.backend.module.point.controller;

import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.error.GlobalExceptionHandler;
import com.dongclaw.backend.common.web.RequestIdFilter;
import com.dongclaw.backend.module.point.service.AdminPointService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AdminPointControllerTest {

    private static final String USER_ID = "01K00000000000000000000000";

    @Mock
    private AdminPointService adminPointService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new AdminPointController(adminPointService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .addFilters(new RequestIdFilter())
                .build();
    }

    @Test
    void shouldReturnPagedTransactions() throws Exception {
        when(adminPointService.page(any())).thenReturn(PageResult.empty(1, 20));

        mockMvc.perform(get("/api/admin/v1/point-transactions")
                        .queryParam("pageNo", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("COMMON_SUCCESS"))
                .andExpect(jsonPath("$.data.total").value("0"));
    }

    @Test
    void shouldRejectAdjustmentWithoutIdempotencyHeader() throws Exception {
        mockMvc.perform(post("/api/admin/v1/users/{userId}/point-adjustments", USER_ID)
                        .contentType("application/json")
                        .content("""
                                {
                                  "pointsDelta": "500",
                                  "reason": "人工补发",
                                  "businessReference": "ORDER-1",
                                  "accountVersion": "0"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[0].field").value("Idempotency-Key"));
    }
}
