/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.auth;

import org.febit.boot.auth.web.WebRequestAuthSubjectResolver;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.WebRequest;

import org.febit.libci.platform.common.auth.Auths;
import org.febit.libci.platform.common.auth.WebRequestAppAuthResolver;
import org.febit.libci.platform.common.domain.auth.AppAuth;

import java.util.List;
import java.util.Optional;

@Component
@lombok.RequiredArgsConstructor
public class WebRequestAuthSubjectResolverImpl implements WebRequestAuthSubjectResolver<AppAuth> {

    private final List<WebRequestAppAuthResolver> resolvers;

    @Override
    public Optional<AppAuth> resolveAuth(WebRequest request) {
        return resolvers.stream()
                .map(resolver -> resolver.resolve(request))
                .filter(Optional::isPresent)
                .findFirst()
                .orElse(Optional.of(Auths.ANONYMOUS));
    }
}
