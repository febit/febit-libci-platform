/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.artifact;

import org.febit.libci.engine.dotenv.DotenvEntry;

import java.util.List;

public record DotenvReport(
        String path,
        List<DotenvEntry> entries
) {

    public DotenvReport {
        entries = List.copyOf(entries);
    }
}
