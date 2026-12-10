/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.util;

import lombok.experimental.UtilityClass;
import lombok.extern.slf4j.Slf4j;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.UUID;

@Slf4j
@UtilityClass
public class InstanceId {

    private static final int SUFFIX_LENGTH = 16;
    private static final int MAX_HOST_LENGTH = 64;

    private static final String VALUE = resolve();

    public static String get() {
        return VALUE;
    }

    private static String resolve() {
        var suffix = UUID.randomUUID().toString().replace("-", "").substring(0, SUFFIX_LENGTH);
        return resolveHost() + '-' + ProcessHandle.current().pid() + '-' + suffix;
    }

    private static String resolveHost() {
        var fromEnv = System.getenv("HOSTNAME");
        var host = fromEnv != null && !fromEnv.isBlank() ? fromEnv : hostFromInetAddress();
        return host.length() <= MAX_HOST_LENGTH ? host : host.substring(0, MAX_HOST_LENGTH);
    }

    private static String hostFromInetAddress() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (UnknownHostException ignored) {
            log.trace("[Instance] Host name unavailable, falling back to 'unknown'");
            return "unknown";
        }
    }
}
