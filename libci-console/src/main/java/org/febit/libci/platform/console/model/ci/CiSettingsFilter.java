/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.ci;

import org.febit.common.jooq.SearchForm;
import org.febit.common.jooq.annotation.*;

import org.febit.libci.platform.common.domain.ci.CiOption;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.jmodel.table.TCiSettings;

import org.jspecify.annotations.Nullable;

import java.util.List;

@lombok.Getter
@lombok.Setter
@OrderMappingBy(CiSettingsOrderMapping.class)
public class CiSettingsFilter implements SearchForm {

    @Nullable
    @Equals(TCiSettings.Columns.GIT_REPO_ID)
    @EcmaSafeId
    private Long gitRepoId;

    @Nullable
    @In(TCiSettings.Columns.KEY)
    private List<CiOption> keys;

    @Nullable
    @EcmaSafeId
    @Equals(TCiSettings.Columns.PROJECT_ID)
    private Long projectId;
}
