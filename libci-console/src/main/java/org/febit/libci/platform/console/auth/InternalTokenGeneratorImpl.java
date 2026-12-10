/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.auth;

import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.auth.AuthTokenCodec;
import org.febit.libci.platform.common.auth.Auths;
import org.febit.libci.platform.common.auth.InternalTokenGenerator;
import org.febit.libci.platform.common.domain.auth.AppAuthImpl;
import org.febit.libci.platform.common.domain.auth.InternalToken;
import org.febit.libci.platform.console.config.InternalTokensProps;

import java.time.Instant;

@Component
@lombok.RequiredArgsConstructor
public class InternalTokenGeneratorImpl implements InternalTokenGenerator {

    private final AuthTokenCodec tokenCodec;
    private final InternalTokensProps props;

    @Override
    public InternalToken forInternal() {
        var expireAt = Instant.now().plusSeconds(props.expireSeconds());
        var authed = AppAuthImpl.ofInternal(Auths.SERVICE_ID);
        var token = tokenCodec.generate(authed, expireAt);
        return new InternalToken(authed.sid(), token, expireAt);
    }
}
