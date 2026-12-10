/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.model.gitea;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class GiteaRefTypesTest {

    @Test
    void tagIsCaseInsensitiveAndTrimmed() {
        assertThat(GiteaRefTypes.isTag("tag")).isTrue();
        assertThat(GiteaRefTypes.isTag(" TAG ")).isTrue();
        assertThat(GiteaRefTypes.isTag("Tag")).isTrue();
    }

    @Test
    void branchIsCaseInsensitiveAndTrimmed() {
        assertThat(GiteaRefTypes.isBranch("branch")).isTrue();
        assertThat(GiteaRefTypes.isBranch(" Branch ")).isTrue();
        assertThat(GiteaRefTypes.isBranch("BRANCH")).isTrue();
    }

    @Test
    void unrelatedRefTypeMatchesNeither() {
        assertThat(GiteaRefTypes.isTag("branch")).isFalse();
        assertThat(GiteaRefTypes.isBranch("tag")).isFalse();
        assertThat(GiteaRefTypes.isTag("heads")).isFalse();
    }
}
