/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.auth;

import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

@Component
@lombok.RequiredArgsConstructor
public class AuthMetrics {

    private static final String LOGIN_FAILED = "auth.login.failed";

    private final MeterRegistry registry;

    public void loginFailed(String reason) {
        registry.counter(LOGIN_FAILED, "reason", reason).increment();
    }
}
