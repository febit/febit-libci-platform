/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.web;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.common.web.ClientIpResolver;

import org.jspecify.annotations.Nullable;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ClientIpResolverTest {

    private static ClientIpResolver resolver(List<String> trustedProxies) {
        return ClientIpResolver.of(trustedProxies, ClientIpResolver.DEFAULT_HEADER);
    }

    private static MockHttpServletRequest request(String remoteAddr, @Nullable String forwardedFor) {
        var request = new MockHttpServletRequest();
        request.setRemoteAddr(remoteAddr);
        if (forwardedFor != null) {
            request.addHeader(ClientIpResolver.DEFAULT_HEADER, forwardedFor);
        }
        return request;
    }

    /**
     * Without a declared proxy nothing can be trusted: accepting a header here would let any client name itself.
     */
    @Test
    void ignoresTheHeaderWhenNoProxyIsTrusted() {
        var resolver = resolver(List.of());

        assertEquals("203.0.113.7",
                resolver.resolve(request("203.0.113.7", "1.2.3.4")));
    }

    @TableTest("""
            Scenario                    | trustedProxies                | remoteAddr | forwardedFor                  | expectClient
            single hop                  | 10.0.0.0/8                    | 10.1.2.3   | 203.0.113.7                   | 203.0.113.7
            proxy appended its own hop  | 10.0.0.0/8                    | 10.1.2.3   | 203.0.113.7, 10.1.2.3         | 203.0.113.7
            two trusted hops            | 10.0.0.0/8, 192.168.0.0/16    | 10.1.2.3   | 203.0.113.7, 192.168.1.9, 10.1.2.3 | 203.0.113.7
            client forged a prefix      | 10.0.0.0/8                    | 10.1.2.3   | 6.6.6.6, 203.0.113.7, 10.1.2.3 | 203.0.113.7
            whole chain is trusted      | 10.0.0.0/8                    | 10.1.2.3   | 10.9.9.9, 10.1.2.3            | 10.1.2.3
            hostname in the header      | 10.0.0.0/8                    | 10.1.2.3   | evil.example.com, 203.0.113.7 | 203.0.113.7
            header blank                | 10.0.0.0/8                    | 10.1.2.3   | "   "                         | 10.1.2.3
            header missing              | 10.0.0.0/8                    | 10.1.2.3   |                               | 10.1.2.3
            peer outside the ranges     | 10.0.0.0/8                    | 8.8.8.8    | 203.0.113.7                   | 8.8.8.8
            ipv6 peer and hop           | 2001:db8::/32                 | 2001:db8::1 | 2001:db9::7                  | 2001:db9:0:0:0:0:0:7
            """)
    void resolvesTheClientBehindTrustedProxies(
            String trustedProxies, String remoteAddr, String forwardedFor, String expectClient) {
        var resolver = resolver(List.of(trustedProxies.split(",\\s*")));

        assertEquals(expectClient,
                resolver.resolve(request(remoteAddr, forwardedFor)));
    }

    /**
     * A proxy that rewrites a single-value header is configured by name; the same right-to-left rule still applies.
     */
    @Test
    void readsTheConfiguredHeaderName() {
        var resolver = ClientIpResolver.of(List.of("10.0.0.0/8"), "X-Real-IP");
        var request = new MockHttpServletRequest();
        request.setRemoteAddr("10.1.2.3");
        request.addHeader("X-Real-IP", "203.0.113.7");

        assertEquals("203.0.113.7", resolver.resolve(request));
    }

    @Test
    void rejectsAnInvalidRangeAtStartup() {
        assertThrows(IllegalArgumentException.class, () -> resolver(List.of("10.0.0.0/33")));
        assertThrows(IllegalArgumentException.class, () -> resolver(List.of("not-a-range")));
    }
}
