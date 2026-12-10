/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab;

import lombok.experimental.UtilityClass;

@UtilityClass
public class GitLabClient {

    public static final String GROUP = "libci.gitlab";

    public static final String HEADER_TOTAL = "X-Total";
    public static final long TOTAL_ABSENT = -1;
}
