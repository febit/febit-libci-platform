/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.job;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertConditionsForFields;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertOnlyDefaultConditions;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertSortWhitelist;

class JobFilterTest {

    @Test
    void projectId() {
        assertConditionsForFields(JobFilter.class, List.of("projectId"),
                "\"project_id\" = ?");
    }

    @Test
    void gitRepoId() {
        assertConditionsForFields(JobFilter.class, List.of("gitRepoId"),
                "\"git_repo_id\" = ?");
    }

    @Test
    void gitRepoIds() {
        assertConditionsForFields(JobFilter.class, List.of("gitRepoIds"),
                "\"git_repo_id\" in (?)");
    }

    @Test
    void pipelineId() {
        assertConditionsForFields(JobFilter.class, List.of("pipelineId"),
                "\"pipeline_id\" = ?");
    }

    @Test
    void pipelinePlanId() {
        assertConditionsForFields(JobFilter.class, List.of("pipelinePlanId"),
                "\"pipeline_plan_id\" = ?");
    }

    @Test
    void jobPlanId() {
        assertConditionsForFields(JobFilter.class, List.of("jobPlanId"),
                "\"job_plan_id\" = ?");
    }

    @Test
    void iid() {
        assertConditionsForFields(JobFilter.class, List.of("iid"),
                "\"iid\" = ?");
    }

    @Test
    void beforeId() {
        assertConditionsForFields(JobFilter.class, List.of("beforeId"),
                "\"id\" < ?");
    }

    @Test
    void afterId() {
        assertConditionsForFields(JobFilter.class, List.of("afterId"),
                "\"id\" > ?");
    }

    @Test
    void accessBy() {
        assertConditionsForFields(JobFilter.class, List.of("accessBy"),
                "(\"workflow\".\"job\".\"project_id\" in (select " +
                "\"iam\".\"project_member\".\"project_id\" from " +
                "\"iam\".\"project_member\" where " +
                "(\"iam\".\"project_member\".\"account_id\" = ? and " +
                "\"iam\".\"project_member\".\"project_id\" in (select " +
                "\"iam\".\"project\".\"id\" from \"iam\".\"project\" where " +
                "\"iam\".\"project\".\"deleted_at\" is null))) or " +
                "\"workflow\".\"job\".\"project_id\" in (select " +
                "\"iam\".\"project\".\"id\" from \"iam\".\"project\" where " +
                "(\"iam\".\"project\".\"deleted_at\" is null and " +
                "\"iam\".\"project\".\"visibility\" in (?, ?))))");
    }

    @Test
    void emptyValuesKeepDefaults() {
        assertOnlyDefaultConditions(JobFilter.class);
    }

    @Test
    void sortWhitelist() {
        assertSortWhitelist(JobFilter.class);
    }
}
