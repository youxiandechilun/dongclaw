package com.dongclaw.backend.common.error;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.web.RequestIdFilter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.blankOrNullString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new ExceptionTestController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .addFilters(new RequestIdFilter())
                .build();
    }

    @Test
    void shouldHandleBusinessException() throws Exception {
        mockMvc.perform(get("/test/exceptions/business")
                        .header(RequestIdFilter.REQUEST_ID_HEADER, "business-request"))
                .andExpect(status().isConflict())
                .andExpect(header().string(RequestIdFilter.REQUEST_ID_HEADER, "business-request"))
                .andExpect(jsonPath("$.code").value(BusinessCode.COMMON_VERSION_CONFLICT))
                .andExpect(jsonPath("$.message").value("数据版本冲突"))
                .andExpect(jsonPath("$.data").isEmpty())
                .andExpect(jsonPath("$.errors", empty()))
                .andExpect(jsonPath("$.requestId").value("business-request"));
    }

    @Test
    void shouldHandleValidationFailureWithFieldErrors() throws Exception {
        mockMvc.perform(post("/test/exceptions/validation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(BusinessCode.COMMON_VALIDATION_FAILED))
                .andExpect(jsonPath("$.message").value("请求参数不符合要求"))
                .andExpect(jsonPath("$.errors[0].field").value("reason"))
                .andExpect(jsonPath("$.errors[0].code").value("REQUIRED"))
                .andExpect(jsonPath("$.errors[0].message").value("操作原因不能为空"))
                .andExpect(jsonPath("$.requestId", not(blankOrNullString())));
    }

    @Test
    void shouldHideUnexpectedExceptionDetails() throws Exception {
        mockMvc.perform(get("/test/exceptions/unexpected"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value(BusinessCode.SYSTEM_INTERNAL_ERROR))
                .andExpect(jsonPath("$.errors", empty()))
                .andExpect(jsonPath("$.requestId", not(blankOrNullString())))
                .andExpect(content().string(not(org.hamcrest.Matchers.containsString("IllegalStateException"))))
                .andExpect(content().string(not(org.hamcrest.Matchers.containsString("internal detail"))));
    }

    @Test
    void shouldReturnUnsupportedMediaTypeInsteadOfInternalError() throws Exception {
        mockMvc.perform(post("/test/exceptions/upload")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value(BusinessCode.COMMON_VALIDATION_FAILED))
                .andExpect(jsonPath("$.message").value("请求内容类型不受支持"))
                .andExpect(jsonPath("$.requestId", not(blankOrNullString())));
    }

    @Test
    void shouldReturnValidationFailureWhenMultipartPartIsMissing() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .multipart("/test/exceptions/upload"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(BusinessCode.COMMON_VALIDATION_FAILED))
                .andExpect(jsonPath("$.requestId", not(blankOrNullString())));
    }

    @RestController
    @RequestMapping("/test/exceptions")
    private static class ExceptionTestController {

        @GetMapping("/business")
        ApiResponse<Void> business() {
            throw new BusinessException(
                    BusinessCode.COMMON_VERSION_CONFLICT,
                    "数据版本冲突");
        }

        @PostMapping("/validation")
        ApiResponse<Void> validation(@Valid @RequestBody ValidationRequest request) {
            return ApiResponse.success(null);
        }

        @GetMapping("/unexpected")
        ApiResponse<Void> unexpected() {
            throw new IllegalStateException("internal detail");
        }

        @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
        ApiResponse<Void> upload(@RequestPart("file") MultipartFile file) {
            return ApiResponse.success(null);
        }
    }

    private record ValidationRequest(
            @NotBlank(message = "操作原因不能为空") String reason) {
    }
}
