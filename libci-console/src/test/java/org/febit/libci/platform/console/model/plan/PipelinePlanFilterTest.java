/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.plan;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertConditionsForFields;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertOnlyDefaultConditions;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertSortWhitelist;

class PipelinePlanFilterTest {

    @Test
    void gitRepoId() {
        assertConditionsForFields(PipelinePlanFilter.class, List.of("gitRepoId"),
                "\"git_repo_id\" = ?");
    }

    @Test
    void ref() {
        assertConditionsForFields(PipelinePlanFilter.class, List.of("ref"),
                "\"ref\" = ?");
    }

    @Test
    void entry() {
        assertConditionsForFields(PipelinePlanFilter.class, List.of("entry"),
                "\"entry\" = ?");
    }

    @Test
    void accessBy() {
        assertConditionsForFields(PipelinePlanFilter.class, List.of("accessBy"),
                "(\"workflow\".\"pipeline_plan\".\"project_id\" in (select " +
                "\"iam\".\"project_member\".\"project_id\" from " +
                "\"iam\".\"project_member\" where " +
                "(\"iam\".\"project_member\".\"account_id\" = ? and " +
                "\"iam\".\"project_member\".\"project_id\" in (select " +
                "\"iam\".\"project\".\"id\" from \"iam\".\"project\" where " +
                "\"iam\".\"project\".\"deleted_at\" is null))) or " +
                "\"workflow\".\"pipeline_plan\".\"project_id\" in (select " +
                "\"iam\".\"project\".\"id\" from \"iam\".\"project\" where " +
                "(\"iam\".\"project\".\"deleted_at\" is null and " +
                "\"iam\".\"project\".\"visibility\" in (?, ?))))");
    }

    @Test
    void emptyValuesKeepDefaults() {
        assertOnlyDefaultConditions(PipelinePlanFilter.class);
    }

    @Test
    void sortWhitelist() {
        assertSortWhitelist(PipelinePlanFilter.class);
    }
}
