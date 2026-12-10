/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.net;

import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CidrTest {

    @TableTest("""
            Scenario                   | range          | address      | matches
            inside an ipv4 block      | 10.0.0.0/8     | 10.1.2.3     | true
            outside an ipv4 block     | 10.0.0.0/8     | 11.1.2.3     | false
            class c host range        | 192.168.1.0/24 | 192.168.1.9  | true
            class c next block        | 192.168.1.0/24 | 192.168.2.9  | false
            non byte aligned prefix   | 172.16.0.0/12  | 172.16.5.5   | true
            non byte aligned outside  | 172.16.0.0/12  | 172.32.5.5   | false
            bare address is a host    | 10.1.2.3       | 10.1.2.3     | true
            bare address other host   | 10.1.2.3       | 10.1.2.4     | false
            ipv6 block                | 2001:db8::/32  | 2001:db8::1  | true
            ipv6 outside the block    | 2001:db8::/32  | 2001:db9::1  | false
            mixed families never match | 10.0.0.0/8    | 2001:db8::1  | false
            """)
    void matchesAddressInRange(String range, String address, boolean matches) {
        var cidr = Cidr.parse(range);
        var candidate = Objects.requireNonNull(Cidr.parseLiteral(address));

        assertEquals(matches, cidr.matches(candidate));
    }

    @Test
    void rejectsMalformedRanges() {
        assertThrows(IllegalArgumentException.class, () -> Cidr.parse("10.0.0.0/33"));
        assertThrows(IllegalArgumentException.class, () -> Cidr.parse("10.0.0.0/-1"));
        assertThrows(IllegalArgumentException.class, () -> Cidr.parse("10.0.0.0/abc"));
        assertThrows(IllegalArgumentException.class, () -> Cidr.parse("example.com"));
        assertThrows(IllegalArgumentException.class, () -> Cidr.parse(""));
    }

    /**
     * A forwarded header is attacker controlled: parsing it must never turn into a DNS lookup.
     */
    @Test
    void parsesOnlyLiterals() {
        assertNull(Cidr.parseLiteral("example.com"));
        assertNull(Cidr.parseLiteral("evil.example.com:443"));
        assertNull(Cidr.parseLiteral("999.1.1.1"));
        assertNull(Cidr.parseLiteral("1.2.3"));
        assertNull(Cidr.parseLiteral(""));
        assertNull(Cidr.parseLiteral(null));

        assertNotNull(Cidr.parseLiteral(" 10.1.2.3 "));
        assertNotNull(Cidr.parseLiteral("2001:db8::1"));
    }
}
