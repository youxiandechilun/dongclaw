package com.dongclaw.backend.common.web;

import jakarta.servlet.ServletException;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

class RequestIdFilterTest {

    private final RequestIdFilter filter = new RequestIdFilter();

    @Test
    void shouldReuseRequestIdFromHeader() throws ServletException, IOException {
        final MockHttpServletRequest request = new MockHttpServletRequest();
        final MockHttpServletResponse response = new MockHttpServletResponse();
        request.addHeader(RequestIdFilter.REQUEST_ID_HEADER, "request-from-client");

        filter.doFilter(request, response, (servletRequest, servletResponse) -> {
            assertThat(RequestContext.requestId()).isEqualTo("request-from-client");
            assertThat(MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY)).isEqualTo("request-from-client");
        });

        assertThat(response.getHeader(RequestIdFilter.REQUEST_ID_HEADER)).isEqualTo("request-from-client");
        assertThat(MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY)).isNull();
    }

    @Test
    void shouldGenerateRequestIdWhenHeaderIsMissing() throws ServletException, IOException {
        final MockHttpServletRequest request = new MockHttpServletRequest();
        final MockHttpServletResponse response = new MockHttpServletResponse();
        final String[] requestIdInChain = new String[1];

        filter.doFilter(request, response, (servletRequest, servletResponse) ->
                requestIdInChain[0] = RequestContext.requestId());

        assertThat(requestIdInChain[0]).isNotBlank();
        assertThat(response.getHeader(RequestIdFilter.REQUEST_ID_HEADER)).isEqualTo(requestIdInChain[0]);
        assertThat(MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY)).isNull();
    }

    @Test
    void shouldReplaceOversizedRequestId() throws ServletException, IOException {
        final MockHttpServletRequest request = new MockHttpServletRequest();
        final MockHttpServletResponse response = new MockHttpServletResponse();
        request.addHeader(RequestIdFilter.REQUEST_ID_HEADER, "x".repeat(129));
        final String[] requestIdInChain = new String[1];

        filter.doFilter(request, response, (servletRequest, servletResponse) ->
                requestIdInChain[0] = RequestContext.requestId());

        assertThat(requestIdInChain[0]).hasSize(36);
        assertThat(requestIdInChain[0]).isNotEqualTo("x".repeat(129));
        assertThat(response.getHeader(RequestIdFilter.REQUEST_ID_HEADER)).isEqualTo(requestIdInChain[0]);
    }
}
