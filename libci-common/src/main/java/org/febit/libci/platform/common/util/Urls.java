/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.util;

import lombok.experimental.UtilityClass;

import java.net.URI;

@UtilityClass
public class Urls {

    public static String requireAbsolute(String url, String property) {
        try {
            var uri = URI.create(url);
            var scheme = uri.getScheme();
            if (uri.getHost() == null || !("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))) {
                throw new IllegalArgumentException("not an absolute HTTP(S) URL");
            }
            return url;
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException(property + " must be an absolute HTTP(S) URL", ex);
        }
    }
}
