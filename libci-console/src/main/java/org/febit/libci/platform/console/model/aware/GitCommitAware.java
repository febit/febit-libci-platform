/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.aware;

import org.febit.libci.platform.console.model.lite.GitCommitLiteVO;

import org.jspecify.annotations.Nullable;


public interface GitCommitAware {

    @Nullable
    Long getGitRepoId();

    @Nullable
    String getCommitSha();

    void setGitCommit(@Nullable GitCommitLiteVO gitCommit);
}
