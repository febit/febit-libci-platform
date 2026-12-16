/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.config;

import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import org.febit.libci.platform.common.domain.operation.Actors;
import org.febit.libci.platform.common.web.ActorKeys;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class WebActorMvcConfigurer implements WebMvcConfigurer {

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new ActorHeaderInterceptor())
                .addPathPatterns("/api/**");
    }

    static class ActorHeaderInterceptor implements HandlerInterceptor {

        @Override
        public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
            var actor = Actors.decode(request.getHeader(ActorKeys.HEADER_NAME));
            if (actor != null) {
                request.setAttribute(ActorKeys.REQUEST_ATTR, actor);
            }
            return true;
        }
    }
}
