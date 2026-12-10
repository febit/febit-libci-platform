/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.web;

import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import org.febit.libci.platform.common.net.Cidr;

import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;

import jakarta.servlet.http.HttpServletRequest;
import java.net.InetAddress;
import java.util.List;

@RequiredArgsConstructor
public class ClientIpResolver {

    public static final String DEFAULT_HEADER = "X-Forwarded-For";

    private final List<Cidr> trustedProxies;
    private final String header;

    public static ClientIpResolver of(List<String> trustedProxies, String header) {
        // A bad range must fail the deployment: the trust boundary is never widened silently.
        var trusted = trustedProxies.stream()
                .map(Cidr::parse)
                .toList();
        return new ClientIpResolver(trusted, header);
    }

    public String resolve(HttpServletRequest request) {
        var peer = request.getRemoteAddr();
        var peerAddress = Cidr.parseLiteral(peer);
        if (peerAddress == null || !isTrusted(peerAddress)) {
            return peer;
        }
        return firstUntrusted(request.getHeader(header), peer);
    }

    @Nullable
    public String resolve() {
        var attrs = RequestContextHolder.getRequestAttributes();
        if (!(attrs instanceof ServletRequestAttributes servletAttrs)) {
            return null;
        }
        return resolve(servletAttrs.getRequest());
    }

    private String firstUntrusted(@Nullable String headerValue, String peer) {
        if (headerValue == null || headerValue.isBlank()) {
            return peer;
        }
        var hops = headerValue.split(",");
        for (var i = hops.length - 1; i >= 0; i--) {
            var hop = Cidr.parseLiteral(hops[i]);
            if (hop == null) {
                continue;
            }
            if (!isTrusted(hop)) {
                return hop.getHostAddress();
            }
        }
        return peer;
    }

    private boolean isTrusted(InetAddress address) {
        return trustedProxies.stream().anyMatch(cidr -> cidr.matches(address));
    }
}
