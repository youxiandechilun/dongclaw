package com.dongclaw.backend.module.userauth.controller;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class ClientWebConfiguration implements WebMvcConfigurer {

    private final UserAuthenticationInterceptor userAuthenticationInterceptor;

    public ClientWebConfiguration(UserAuthenticationInterceptor userAuthenticationInterceptor) {
        this.userAuthenticationInterceptor = userAuthenticationInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(userAuthenticationInterceptor)
                .addPathPatterns("/api/client/v1/**")
                .excludePathPatterns(
                        "/api/client/v1/auth/login-methods",
                        "/api/client/v1/auth/verification-codes",
                        "/api/client/v1/auth/login/phone",
                        "/api/client/v1/auth/login/development",
                        "/api/client/v1/auth/login/wechat/**",
                        "/api/client/v1/auth/refresh",
                        "/api/client/v1/boot/self-check");
    }
}
