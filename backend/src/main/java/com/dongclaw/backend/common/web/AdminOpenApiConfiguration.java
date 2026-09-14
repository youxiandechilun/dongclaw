package com.dongclaw.backend.common.web;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.core.jackson.TypeNameResolver;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AdminOpenApiConfiguration {

    static {
        TypeNameResolver.std.setUseFqn(true);
    }

    @Bean
    public OpenAPI dongclawOpenApi() {
        return new OpenAPI().info(new Info()
                .title("dongclaw API")
                .description("dongclaw 管理员端、客户端与公开接口契约")
                .version("v1"));
    }

    @Bean
    public GroupedOpenApi adminOpenApi() {
        return GroupedOpenApi.builder()
                .group("admin")
                .pathsToMatch("/api/admin/v1/**")
                .build();
    }

    @Bean
    public GroupedOpenApi clientOpenApi() {
        return GroupedOpenApi.builder()
                .group("client")
                .pathsToMatch("/api/client/v1/**", "/api/public/v1/**")
                .build();
    }
}
