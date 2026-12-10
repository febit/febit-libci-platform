/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.runner;

import org.jspecify.annotations.NullMarked;


@NullMarked
public sealed interface ScopedRunnerStub
        permits ScopedRunnerStub.System,
        ScopedRunnerStub.Project,
        ScopedRunnerStub.GitRepo {

    static ScopedRunnerStub ofSystem(Long id) {
        return new System(id);
    }

    static ScopedRunnerStub ofProject(Long projectId, Long id) {
        return new Project(projectId, id);
    }

    static ScopedRunnerStub ofGitRepo(Long gitRepoId, Long id) {
        return new GitRepo(gitRepoId, id);
    }

    Long id();

    record System(Long id) implements ScopedRunnerStub {
    }

    record Project(Long projectId, Long id) implements ScopedRunnerStub {
    }

    record GitRepo(Long gitRepoId, Long id) implements ScopedRunnerStub {
    }
}
