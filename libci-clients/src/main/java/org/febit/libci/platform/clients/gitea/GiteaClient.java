/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea;

import lombok.experimental.UtilityClass;

@UtilityClass
public class GiteaClient {

    public static final String GROUP = "libci.gitea";

    public static final String HEADER_TOTAL_COUNT = "x-total-count";
    public static final long TOTAL_COUNT_ABSENT = -1;
}
