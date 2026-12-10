/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.component;

import org.febit.boot.util.Priority;
import org.febit.boot.web.util.ResponseUtils;
import org.febit.lang.protocol.IResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.core.MethodParameter;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

import org.febit.libci.platform.runner.coordinator.util.IGitlabV4Api;

import org.jspecify.annotations.Nullable;

@ControllerAdvice
@ConditionalOnClass({
        ResponseBodyAdvice.class,
})
@Order(Priority.LOWER)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class UnwrapGitlabV4ResponseBodyAdvice implements ResponseBodyAdvice<Object> {

    @Override
    public boolean supports(
            MethodParameter parameter,
            Class<? extends HttpMessageConverter<?>> converterType
    ) {
        return IResponse.class
                .isAssignableFrom(parameter.getParameterType());
    }

    @Override
    @Nullable
    public Object beforeBodyWrite(
            @Nullable Object body,
            MethodParameter parameter,
            MediaType contentType,
            Class<? extends HttpMessageConverter<?>> converterType,
            ServerHttpRequest request,
            ServerHttpResponse response
    ) {
        var uri = request.getURI();
        if (!uri.getPath().startsWith(IGitlabV4Api.API_PREFIX)) {
            return body;
        }
        if (!(body instanceof IResponse<?> res)) {
            return body;
        }
        ResponseUtils.setStatus(response, res);
        if (res.isFailed()) {
            return body;
        }
        return res.data();
    }
}
