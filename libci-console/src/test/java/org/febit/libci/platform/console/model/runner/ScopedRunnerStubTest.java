/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.runner;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ScopedRunnerStubTest {

    @Test
    void factoriesProduceTypedStubs() {
        assertThat(ScopedRunnerStub.ofSystem(5L)).isEqualTo(new ScopedRunnerStub.System(5L));
        assertThat(ScopedRunnerStub.ofProject(7L, 9L)).isEqualTo(new ScopedRunnerStub.Project(7L, 9L));
        assertThat(ScopedRunnerStub.ofGitRepo(3L, 4L)).isEqualTo(new ScopedRunnerStub.GitRepo(3L, 4L));
    }
}
