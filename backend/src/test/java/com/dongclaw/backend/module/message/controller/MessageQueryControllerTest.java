package com.dongclaw.backend.module.message.controller;

import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.error.GlobalExceptionHandler;
import com.dongclaw.backend.common.web.RequestIdFilter;
import com.dongclaw.backend.module.message.service.MessageQueryService;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class MessageQueryControllerTest {

    @Mock
    private MessageQueryService messageQueryService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new MessageQueryController(messageQueryService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .addFilters(new RequestIdFilter())
                .build();
        when(messageQueryService.pageProviders(any())).thenReturn(PageResult.empty(1, 20));
        when(messageQueryService.pageTemplates(any())).thenReturn(PageResult.empty(1, 20));
        when(messageQueryService.pageDeliveries(any())).thenReturn(PageResult.empty(1, 20));
    }

    @Test
    void shouldReturnRealEmptyPagesWithoutFabricatedRows() throws Exception {
        for (String path : new String[]{
                "/api/admin/v1/message-providers",
                "/api/admin/v1/message-templates",
                "/api/admin/v1/message-deliveries"}) {
            mockMvc.perform(get(path).queryParam("pageNo", "1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("COMMON_SUCCESS"))
                    .andExpect(jsonPath("$.data.total").value("0"))
                    .andExpect(jsonPath("$.data.items").isEmpty());
        }
    }
}
