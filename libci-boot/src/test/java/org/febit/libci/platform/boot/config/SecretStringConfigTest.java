/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.config;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.security.SecretString;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class SecretStringConfigTest {

    private final SecretStringConfig config = new SecretStringConfig();

    @Test
    void convertsStringToSecretString() {
        assertEquals(SecretString.of("s3cret"), config.secretStringConverter().convert("s3cret"));
    }

    @Test
    void convertsNullToNull() {
        assertNull(config.secretStringConverter().convert(null));
    }
}
