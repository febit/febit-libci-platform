/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.avatar;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AvatarOwnerTest {

    @Test
    void dirMatchesOwner() {
        assertThat(AvatarOwner.ACCOUNT.dir()).isEqualTo("account");
        assertThat(AvatarOwner.PROJECT.dir()).isEqualTo("project");
        assertThat(AvatarOwner.PROJECT_SPACE.dir()).isEqualTo("project-space");
    }
}
