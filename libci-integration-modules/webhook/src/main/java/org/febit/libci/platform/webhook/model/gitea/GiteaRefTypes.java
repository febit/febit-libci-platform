/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.model.gitea;

import lombok.experimental.UtilityClass;

@UtilityClass
public class GiteaRefTypes {

    private static final String TAG = "tag";
    private static final String BRANCH = "branch";

    public static boolean isTag(String refType) {
        return TAG.equalsIgnoreCase(refType.trim());
    }

    public static boolean isBranch(String refType) {
        return BRANCH.equalsIgnoreCase(refType.trim());
    }
}
