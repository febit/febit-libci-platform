/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import org.jspecify.annotations.Nullable;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GiteaRepoTransfer(
        @Nullable GiteaUser doer,
        @Nullable GiteaUser recipient,
        @Nullable List<GiteaTeam> teams
) {
}
