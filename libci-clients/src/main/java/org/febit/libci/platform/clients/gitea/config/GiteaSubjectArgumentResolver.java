/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea.config;

import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.web.service.invoker.HttpRequestValues;
import org.springframework.web.service.invoker.HttpServiceArgumentResolver;
import org.springframework.web.util.DefaultUriBuilderFactory;

import org.febit.libci.platform.clients.gitea.GiteaSubject;

import org.jspecify.annotations.Nullable;

public class GiteaSubjectArgumentResolver implements HttpServiceArgumentResolver {

    @Override
    public boolean resolve(
            @Nullable Object argument,
            MethodParameter parameter,
            HttpRequestValues.Builder requestValues
    ) {
        if (!(argument instanceof GiteaSubject subject)) {
            return false;
        }

        var uriBuilderFactory = new DefaultUriBuilderFactory(subject.baseUrl());
        // Keeps "/" in template literals unencoded while path variables are encoded as %2F.
        uriBuilderFactory.setEncodingMode(DefaultUriBuilderFactory.EncodingMode.URI_COMPONENT);
        requestValues.setUriBuilderFactory(uriBuilderFactory);

        if (subject instanceof GiteaSubject.WithRepo withRepo) {
            requestValues.setUriVariable("owner", withRepo.owner());
            requestValues.setUriVariable("repo", withRepo.repo());
        }

        var token = subject.token();
        if (token != null) {
            requestValues.addHeader(HttpHeaders.AUTHORIZATION, token.prepend(subject.tokenType().getPrefix()).reveal());
        }
        return true;
    }
}
