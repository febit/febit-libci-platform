/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.auth;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertSame;

class AuthAttrsTest {

    @Test
    void emptyIsSingletonWithNoFields() {
        var e = AuthAttrs.empty();
        assertSame(AuthAttrs.empty(), e);
        assertThat(e.jobId()).isNull();
        assertThat(e.gitRepoId()).isNull();
        assertThat(e.webhookVersion()).isNull();
    }
}
