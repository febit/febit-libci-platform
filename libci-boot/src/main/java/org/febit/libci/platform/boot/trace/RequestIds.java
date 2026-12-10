/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.trace;

import org.febit.libci.platform.common.util.Uuid7;

import lombok.experimental.UtilityClass;
import org.jspecify.annotations.Nullable;

import java.util.regex.Pattern;

@UtilityClass
public class RequestIds {

    private static final Pattern VALID_ID = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]{0,63}");

    public static String resolveOrGenerate(@Nullable String upstream) {
        if (upstream != null && VALID_ID.matcher(upstream).matches()) {
            return upstream;
        }
        return Uuid7.next().toString();
    }
}
