/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.credential;

import java.util.Map;

public interface IssuedCredentialUsageSink {

    IssuedCredentialUsageSink NOOP = batch -> {
    };

    void write(Map<Long, UsageStat> batch);
}
