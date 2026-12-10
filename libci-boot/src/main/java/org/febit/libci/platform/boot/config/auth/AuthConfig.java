/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.config.auth;

import org.febit.boot.auth.AuthSupplier;
import org.febit.boot.auth.AuthSuppliers;
import org.febit.boot.auth.web.RequestAttributeAuthSupplier;
import org.febit.common.jwt.JwtCodec;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.febit.libci.platform.boot.auth.ActorResolver;
import org.febit.libci.platform.common.auth.Auths;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.DelegatedAppAuth;
import org.febit.libci.platform.common.domain.operation.Actor;
import org.febit.libci.platform.common.domain.operation.DelegatedActor;

import java.util.List;

@Configuration
public class AuthConfig {

    @Bean
    public AppAuth appAuthSubject() {
        List<AuthSupplier<AppAuth>> resolvers = List.of(
                Auths.SCOPE::get,
                RequestAttributeAuthSupplier.create(AppAuth.class)
        );
        return DelegatedAppAuth.delegate(
                () -> AuthSuppliers.get(resolvers)
        );
    }

    @Bean
    public Actor actor(ActorResolver resolver) {
        return DelegatedActor.delegate(resolver::resolve);
    }

    @Bean
    public JwtCodec authJwtCodec(
            AuthJwtProps props
    ) {
        return new JwtCodec(props.jwt());
    }
}
