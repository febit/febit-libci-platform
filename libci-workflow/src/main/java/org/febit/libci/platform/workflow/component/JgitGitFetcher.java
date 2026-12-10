/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.component;

import org.eclipse.jgit.api.errors.GitAPIException;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.transport.CredentialsProvider;
import org.febit.boot.util.Errors;
import org.springframework.stereotype.Service;

import org.febit.libci.core.resource.support.jgit.JgitRepoUtils;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.io.IOException;

@Slf4j
@Service
class JgitGitFetcher implements GitFetcher {

    @Override
    public @Nullable String normalizeRef(String url, String ref, @Nullable CredentialsProvider credentials) {
        try {
            return JgitRepoUtils.normalizeRef(url, ref, cmd -> cmd.setCredentialsProvider(credentials));
        } catch (GitAPIException e) {
            log.error("[Workflow] Failed to normalize ref url={} ref={}", url, ref, e);
            throw Errors.SYSTEM.exception(String.format("Failed to normalize ref: %s", ref), e);
        }
    }

    @Override
    public Repository fetch(String url, String revision, @Nullable CredentialsProvider credentials) {
        try {
            return JgitRepoUtils.fetchToMemory(
                    url, revision,
                    fetch -> fetch.setCredentialsProvider(credentials).setDepth(1)
            );
        } catch (GitAPIException | IOException e) {
            log.error("[Workflow] Failed to fetch repository url={} ref={}", url, revision, e);
            throw Errors.SYSTEM.exception(
                    "Failed to fetch repository url={0} revision={1}", url, revision, e
            );
        }
    }
}
