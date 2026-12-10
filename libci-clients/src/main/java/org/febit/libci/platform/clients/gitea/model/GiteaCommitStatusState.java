/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea.model;

import com.fasterxml.jackson.annotation.JsonProperty;

public enum GiteaCommitStatusState {
    @JsonProperty("pending")
    PENDING,
    @JsonProperty("success")
    SUCCESS,
    @JsonProperty("error")
    ERROR,
    @JsonProperty("failure")
    FAILURE,
    @JsonProperty("warning")
    WARNING,
    @JsonProperty("skipped")
    SKIPPED
}
