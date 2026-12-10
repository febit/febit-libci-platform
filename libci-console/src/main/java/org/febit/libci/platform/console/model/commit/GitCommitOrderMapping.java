/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.commit;

import org.febit.common.jooq.annotation.CriterionMapping;

import org.febit.libci.platform.jmodel.table.TGitCommit;

import java.time.Instant;

@lombok.Getter
public class GitCommitOrderMapping {

    @CriterionMapping(TGitCommit.Columns.COMMITTED_AT)
    private Instant committedAt;
}
