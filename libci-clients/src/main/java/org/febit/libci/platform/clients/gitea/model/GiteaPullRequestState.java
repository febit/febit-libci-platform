/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea.model;

import com.fasterxml.jackson.annotation.JsonProperty;

public enum GiteaPullRequestState {
    @JsonProperty("open")
    OPEN,
    @JsonProperty("closed")
    CLOSED
}
