package com.dongclaw.backend.module.system.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class ClientApiRouteCoverageIntegrationTest {

    private static final Pattern ADMIN_ROUTE_PATTERN = Pattern.compile(
            "^\\| (GET|POST|PATCH|DELETE|PUT) \\| `(/api/admin/v1/[^`]+)` \\|",
            Pattern.MULTILINE);

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping handlerMapping;

    @Test
    void shouldExposeAllPreviouslyMissingClientContractRoutes() {
        final Set<String> actual = applicationRoutes();

        assertThat(actual).contains(
                route(HttpMethod.POST, "/api/client/v1/avatars/candidates"),
                route(HttpMethod.POST, "/api/client/v1/avatars/candidates/regenerate"),
                route(HttpMethod.GET, "/api/client/v1/devices/binding"),
                route(HttpMethod.POST, "/api/client/v1/devices/binding"),
                route(HttpMethod.GET, "/api/client/v1/devices/binding/authorization-check"),
                route(HttpMethod.GET, "/api/client/v1/devices/binding/conflict"),
                route(HttpMethod.POST, "/api/client/v1/devices/binding/unbind"),
                route(HttpMethod.GET, "/api/client/v1/devices/login-records"),
                route(HttpMethod.GET, "/api/client/v1/devices/storage"),
                route(HttpMethod.GET, "/api/client/v1/results"),
                route(HttpMethod.GET, "/api/client/v1/results/{fileId}"),
                route(HttpMethod.DELETE, "/api/client/v1/results/{fileId}"),
                route(HttpMethod.GET, "/api/client/v1/results/{fileId}/download"),
                route(HttpMethod.GET, "/api/client/v1/results/{fileId}/preview"),
                route(HttpMethod.POST, "/api/client/v1/results/references"),
                route(HttpMethod.POST, "/api/client/v1/sessions/{sessionId}/export"),
                route(HttpMethod.POST, "/api/client/v1/sessions/{sessionId}/interrupt"),
                route(HttpMethod.GET, "/api/client/v1/sessions/{sessionId}/materials"),
                route(HttpMethod.POST, "/api/client/v1/sessions/{sessionId}/materials"),
                route(HttpMethod.DELETE,
                        "/api/client/v1/sessions/{sessionId}/materials/{materialId}"),
                route(HttpMethod.GET, "/api/client/v1/sessions/search"),
                route(HttpMethod.GET, "/api/client/v1/tasks/permission-prompts/{promptId}"),
                route(HttpMethod.POST,
                        "/api/client/v1/tasks/permission-prompts/{promptId}/resolve"));
    }

    @Test
    void shouldExposeEveryDocumentedAdminContractRoute() throws IOException {
        final String contract = Files.readString(
                Path.of("..", "docs", "管理员前端", "管理员前端接口与开发规范.md"),
                StandardCharsets.UTF_8);
        final Set<String> expected = ADMIN_ROUTE_PATTERN.matcher(contract).results()
                .map(result -> normalize(result.group(1) + " " + result.group(2)))
                .collect(Collectors.toSet());
        final Set<String> actual = applicationRoutes().stream()
                .map(this::normalize)
                .collect(Collectors.toSet());

        assertThat(expected).isNotEmpty();
        assertThat(actual).containsAll(expected);
    }

    private Set<String> applicationRoutes() {
        return handlerMapping.getHandlerMethods().keySet().stream()
                .flatMap(mapping -> mapping.getPatternValues().stream()
                        .flatMap(pattern -> mapping.getMethodsCondition().getMethods().stream()
                                .map(method -> method.name() + " " + pattern)))
                .collect(Collectors.toSet());
    }

    private String normalize(String route) {
        return route.replaceAll("\\{[^/}]+}", "{id}");
    }

    private String route(HttpMethod method, String path) {
        return method.name() + " " + path;
    }
}
