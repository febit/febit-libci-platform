/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.job;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class JobTracePathsTest {

    @Test
    void buildsPipelineScopedLogFile() {
        var store = Path.of("/store");
        var path = JobTracePaths.of(store, 7L, 9L, 3);
        // Shared read/write contract: lives under the store root and is named by jobIid-attempt.
        assertThat(path.startsWith(store)).isTrue();
        assertThat(path.toString()).endsWith("9-3.log");
    }
}
