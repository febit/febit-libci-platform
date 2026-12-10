/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.runner;

import org.febit.common.jooq.SearchForm;
import org.febit.common.jooq.annotation.*;
import org.jooq.Condition;
import org.jooq.DSLContext;

import org.febit.libci.platform.common.domain.runner.RunnerAccessLevel;
import org.febit.libci.platform.common.domain.runner.RunnerScope;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.jmodel.table.TRunner;

import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

@lombok.Getter
@lombok.Setter
@OrderMappingBy(RunnerOrderMapping.class)
public class RunnerFilter implements SearchForm {

    @Override
    public void apply(DSLContext dsl, Consumer<Condition> consumer) {
        consumer.accept(TRunner.RUNNER.DEREGISTERED_AT.isNull());
    }

    @Nullable
    @Size(max = 240)
    @Keyword(value = {
            TRunner.Columns.NAME,
            TRunner.Columns.DESCRIPTION,
    }, ignoreCase = true)
    private String q;

    @Nullable
    @Size(max = 64)
    @Equals(TRunner.Columns.SYSTEM_ID)
    private String systemId;

    @Nullable
    @Equals(TRunner.Columns.SCOPE)
    private RunnerScope scope;

    @Nullable
    @EcmaSafeId
    @Equals(TRunner.Columns.PROJECT_ID)
    private Long projectId;

    @Nullable
    @EcmaSafeId
    @Equals(TRunner.Columns.GIT_REPO_ID)
    private Long gitRepoId;

    @Nullable
    @Equals(TRunner.Columns.ACCESS_LEVEL)
    private RunnerAccessLevel accessLevel;

    @Nullable
    @Equals(TRunner.Columns.LOCKED)
    private Boolean locked;

    @Nullable
    @Equals(TRunner.Columns.RUN_UNTAGGED)
    private Boolean runUntagged;

    @Nullable
    @Equals(TRunner.Columns.ENABLED)
    private Boolean enabled;
}
