/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UrlsTest {

    private static final String PROPERTY = "app.url";

    @Test
    void returnsAbsoluteUrlUnchanged() {
        assertThat(Urls.requireAbsolute("https://example.com/path", PROPERTY))
                .isEqualTo("https://example.com/path");
    }

    @Test
    void rejectsUrlWithoutHost() {
        assertThatThrownBy(() -> Urls.requireAbsolute("relative/path", PROPERTY))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(PROPERTY);
    }

    @Test
    void rejectsNonHttpScheme() {
        assertThatThrownBy(() -> Urls.requireAbsolute("ftp://example.com", PROPERTY))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(PROPERTY);
    }
}
