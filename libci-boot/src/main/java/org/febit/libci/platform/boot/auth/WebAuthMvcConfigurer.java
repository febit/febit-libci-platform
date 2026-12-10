/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.auth;

import org.febit.boot.auth.web.AuthHandlerInterceptor;
import org.febit.boot.auth.web.WebAuthHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import org.febit.libci.platform.common.domain.auth.AppAuth;

@Component
@lombok.RequiredArgsConstructor
public class WebAuthMvcConfigurer implements WebMvcConfigurer {

    private final WebAuthHandler<AppAuth> authHandler;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(AuthHandlerInterceptor.create(authHandler))
                .addPathPatterns("/api/**")
                .excludePathPatterns("/api/ws");
    }
}
