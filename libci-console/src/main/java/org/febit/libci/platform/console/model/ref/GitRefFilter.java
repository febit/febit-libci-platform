/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.ref;

import org.febit.common.jooq.SearchForm;
import org.febit.common.jooq.annotation.*;

import org.febit.libci.platform.common.domain.git.GitRefKind;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.jmodel.table.TGitRef;

import jakarta.validation.constraints.Size;


@lombok.Getter
@lombok.Setter
public class GitRefFilter implements SearchForm {

    @EcmaSafeId
    @Equals(TGitRef.Columns.REPO_ID)
    private Long repoId;

    @Equals(TGitRef.Columns.KIND)
    private GitRefKind kind;

    @Size(max = 240)
    @Keyword(value = TGitRef.Columns.NAME, ignoreCase = true)
    private String q;
}
