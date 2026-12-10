/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.pipeline;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertConditionsForFields;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertOnlyDefaultConditions;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertSortWhitelist;

class PipelineFilterTest {

    @Test
    void planId() {
        assertConditionsForFields(PipelineFilter.class, List.of("planId"),
                "\"plan_id\" = ?");
    }

    @Test
    void projectId() {
        assertConditionsForFields(PipelineFilter.class, List.of("projectId"),
                "\"project_id\" = ?");
    }

    @Test
    void gitRepoId() {
        assertConditionsForFields(PipelineFilter.class, List.of("gitRepoId"),
                "\"git_repo_id\" = ?");
    }

    @Test
    void gitRepoIds() {
        assertConditionsForFields(PipelineFilter.class, List.of("gitRepoIds"),
                "\"git_repo_id\" in (?)");
    }

    @Test
    void status() {
        assertConditionsForFields(PipelineFilter.class, List.of("status"),
                "\"status\" = ?");
    }

    @Test
    void beforeIid() {
        assertConditionsForFields(PipelineFilter.class, List.of("beforeIid"),
                "\"iid\" < ?");
    }

    @Test
    void afterIid() {
        assertConditionsForFields(PipelineFilter.class, List.of("afterIid"),
                "\"iid\" > ?");
    }

    @Test
    void accessBy() {
        assertConditionsForFields(PipelineFilter.class, List.of("accessBy"),
                "(\"workflow\".\"pipeline\".\"project_id\" in (select " +
                "\"iam\".\"project_member\".\"project_id\" from " +
                "\"iam\".\"project_member\" where " +
                "(\"iam\".\"project_member\".\"account_id\" = ? and " +
                "\"iam\".\"project_member\".\"project_id\" in (select " +
                "\"iam\".\"project\".\"id\" from \"iam\".\"project\" where " +
                "\"iam\".\"project\".\"deleted_at\" is null))) or " +
                "\"workflow\".\"pipeline\".\"project_id\" in (select " +
                "\"iam\".\"project\".\"id\" from \"iam\".\"project\" where " +
                "(\"iam\".\"project\".\"deleted_at\" is null and " +
                "\"iam\".\"project\".\"visibility\" in (?, ?))))");
    }

    @Test
    void emptyValuesKeepDefaults() {
        assertOnlyDefaultConditions(PipelineFilter.class);
    }

    @Test
    void sortWhitelist() {
        assertSortWhitelist(PipelineFilter.class);
    }
}
