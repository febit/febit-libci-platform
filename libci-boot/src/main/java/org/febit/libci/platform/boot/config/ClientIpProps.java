/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import org.febit.libci.platform.common.web.ClientIpResolver;

import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * How the client address is read off an inbound request.
 *
 * <p>An empty {@code trustedProxies} trusts no forwarding header at all: the socket peer is the only answer.
 */
@Validated
@ConfigurationProperties(prefix = "app.http.client-ip", ignoreUnknownFields = false)
public record ClientIpProps(
        @Nullable
        List<String> trustedProxies,

        @Nullable
        String header
) {

    public ClientIpProps {
        trustedProxies = trustedProxies == null ? List.of() : List.copyOf(trustedProxies);
        header = header == null || header.isBlank() ? ClientIpResolver.DEFAULT_HEADER : header.trim();
    }
}
