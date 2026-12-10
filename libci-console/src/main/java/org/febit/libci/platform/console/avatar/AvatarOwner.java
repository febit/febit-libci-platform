/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.avatar;

@lombok.RequiredArgsConstructor
public enum AvatarOwner {

    ACCOUNT("account"),
    PROJECT("project"),
    PROJECT_SPACE("project-space"),
    ;

    private final String dir;

    public String dir() {
        return dir;
    }
}
