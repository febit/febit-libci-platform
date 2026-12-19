/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.component.git;

import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.transport.CredentialsProvider;

import org.jspecify.annotations.Nullable;

public interface GitFetcher {

    @Nullable
    String normalizeRef(String url, String ref, @Nullable CredentialsProvider credentials);

    Repository fetch(String url, String revision, @Nullable CredentialsProvider credentials);
}
