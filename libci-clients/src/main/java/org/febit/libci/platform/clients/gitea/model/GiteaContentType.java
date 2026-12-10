/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea.model;

import com.fasterxml.jackson.annotation.JsonProperty;

public enum GiteaContentType {
    @JsonProperty("file")
    FILE,
    @JsonProperty("dir")
    DIR,
    @JsonProperty("symlink")
    SYMLINK,
    @JsonProperty("submodule")
    SUBMODULE
}
