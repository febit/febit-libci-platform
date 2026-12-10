/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.commit;

import org.febit.common.jooq.SearchForm;
import org.febit.common.jooq.annotation.*;

import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.jmodel.table.TGitCommit;

import org.jspecify.annotations.Nullable;


@lombok.Getter
@lombok.Setter
@OrderMappingBy(GitCommitOrderMapping.class)
public class GitCommitFilter implements SearchForm {

    @Nullable
    @Equals(TGitCommit.Columns.REPO_ID)
    @EcmaSafeId
    private Long repoId;
}
