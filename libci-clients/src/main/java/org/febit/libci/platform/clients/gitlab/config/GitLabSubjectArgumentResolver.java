/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab.config;

import org.springframework.core.MethodParameter;
import org.springframework.web.service.invoker.HttpRequestValues;
import org.springframework.web.service.invoker.HttpServiceArgumentResolver;
import org.springframework.web.util.DefaultUriBuilderFactory;

import org.febit.libci.platform.clients.gitlab.GitLabSubject;

import org.jspecify.annotations.Nullable;

public class GitLabSubjectArgumentResolver implements HttpServiceArgumentResolver {

    @Override
    public boolean resolve(
            @Nullable Object argument,
            MethodParameter parameter,
            HttpRequestValues.Builder requestValues
    ) {
        if (!(argument instanceof GitLabSubject subject)) {
            return false;
        }

        var uriBuilderFactory = new DefaultUriBuilderFactory(subject.baseUrl());
        // Keeps "/" in template literals unencoded while path variables are encoded as %2F.
        uriBuilderFactory.setEncodingMode(DefaultUriBuilderFactory.EncodingMode.URI_COMPONENT);
        requestValues.setUriBuilderFactory(uriBuilderFactory);

        if (subject instanceof GitLabSubject.WithProject withProject) {
            requestValues.setUriVariable("project", withProject.project());
        }

        var token = subject.token();
        if (token != null) {
            var tokenType = subject.tokenType();
            requestValues.addHeader(tokenType.getHeader(), token.prepend(tokenType.getPrefix()).reveal());
        }
        return true;
    }
}
