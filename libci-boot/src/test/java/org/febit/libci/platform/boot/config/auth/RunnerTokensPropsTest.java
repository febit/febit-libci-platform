/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.config.auth;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RunnerTokensPropsTest {

    @Test
    void rejectsJobMaxBelowJobDefault() {
        var error = assertThrows(IllegalArgumentException.class,
                () -> new RunnerTokensProps(3600, 100, 50));

        assertThat(error).hasMessageContaining("job-max-expire-seconds (50)")
                .hasMessageContaining("job-expire-seconds (100)");
    }

    @Test
    void acceptsEqualJobExpiryBounds() {
        assertThat(new RunnerTokensProps(3600, 100, 100)).isNotNull();
    }
}
