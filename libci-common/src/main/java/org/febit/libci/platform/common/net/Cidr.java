/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.net;

import org.jspecify.annotations.Nullable;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.regex.Pattern;

/**
 * Addresses are never resolved: a forwarded header carries literals, and handing a hostname to
 * {@link InetAddress#getByName} would turn header parsing into a DNS lookup.
 */
@lombok.RequiredArgsConstructor(access = lombok.AccessLevel.PRIVATE)
public final class Cidr {

    private static final Pattern IPV4 = Pattern.compile("\\d{1,3}(\\.\\d{1,3}){3}");

    private final byte[] network;
    private final int prefixLength;

    public static Cidr parse(String spec) {
        var text = spec.trim();
        var slash = text.indexOf('/');
        var addressPart = slash < 0 ? text : text.substring(0, slash);
        var address = parseLiteral(addressPart);
        if (address == null) {
            throw new IllegalArgumentException("Invalid CIDR address: " + spec);
        }
        var bytes = address.getAddress();
        var maxPrefix = bytes.length * 8;
        var prefix = maxPrefix;
        if (slash >= 0) {
            try {
                prefix = Integer.parseInt(text.substring(slash + 1).trim());
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Invalid CIDR prefix: " + spec, e);
            }
            if (prefix < 0 || prefix > maxPrefix) {
                throw new IllegalArgumentException("CIDR prefix out of range: " + spec);
            }
        }
        return new Cidr(bytes, prefix);
    }

    @Nullable
    public static InetAddress parseLiteral(@Nullable String value) {
        if (value == null) {
            return null;
        }
        var text = value.trim();
        if (text.isEmpty()) {
            return null;
        }
        if (IPV4.matcher(text).matches()) {
            return parseIpv4(text);
        }
        if (text.indexOf(':') < 0) {
            return null;
        }
        try {
            return InetAddress.ofLiteral(text);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    @Nullable
    private static InetAddress parseIpv4(String text) {
        var parts = text.split("\\.");
        var bytes = new byte[4];
        for (var i = 0; i < parts.length; i++) {
            var octet = Integer.parseInt(parts[i]);
            if (octet > 255) {
                return null;
            }
            bytes[i] = (byte) octet;
        }
        try {
            return InetAddress.getByAddress(bytes);
        } catch (UnknownHostException e) {
            return null;
        }
    }

    public boolean matches(InetAddress address) {
        var candidate = address.getAddress();
        if (candidate.length != network.length) {
            return false;
        }
        var wholeBytes = prefixLength / 8;
        for (var i = 0; i < wholeBytes; i++) {
            if (candidate[i] != network[i]) {
                return false;
            }
        }
        var remainingBits = prefixLength % 8;
        if (remainingBits == 0) {
            return true;
        }
        var mask = (0xFF << (8 - remainingBits)) & 0xFF;
        return (candidate[wholeBytes] & mask) == (network[wholeBytes] & mask);
    }
}
