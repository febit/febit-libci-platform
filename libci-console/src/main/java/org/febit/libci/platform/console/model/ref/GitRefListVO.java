/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.ref;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.common.domain.git.GitDataSource;

import java.util.List;

@lombok.Getter
@lombok.Setter
@JsonPropertyOrder({
        "source",
        "rows",
})
public class GitRefListVO {

    private GitDataSource source;
    private List<GitRefVO> rows = List.of();
}
