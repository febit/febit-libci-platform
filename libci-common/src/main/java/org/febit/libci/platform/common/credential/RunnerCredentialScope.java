/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.credential;

import org.febit.libci.platform.common.domain.iam.IssuedCredentialScope;
import org.febit.libci.platform.common.domain.runner.RunnerScope;

import org.jspecify.annotations.Nullable;

public record RunnerCredentialScope(
        IssuedCredentialScope scope,
        String id
) {

    @Nullable
    public static RunnerCredentialScope of(
            @Nullable RunnerScope scope, @Nullable Long projectId, @Nullable Long gitRepoId
    ) {
        if (scope == null) {
            return null;
        }
        return switch (scope) {
            case PROJECT ->
                    projectId == null ? null : new RunnerCredentialScope(
                            IssuedCredentialScope.PROJECT, String.valueOf(projectId));
            case GIT_REPO ->
                    gitRepoId == null ? null : new RunnerCredentialScope(
                            IssuedCredentialScope.GIT_REPO, String.valueOf(gitRepoId));
            case SYSTEM -> null;
        };
    }
}
