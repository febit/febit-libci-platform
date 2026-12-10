/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.git;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.febit.libci.platform.console.model.SearchFormFilterFixture.NOT_DELETED;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertConditionsForFields;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertNotDeletedByDefault;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertSortWhitelist;

class GitRepoFilterTest {

    @Test
    void q() {
        assertConditionsForFields(GitRepoFilter.class, List.of("q"),
                NOT_DELETED,
                "(lower(\"name\") like ('%' || " +
                "replace(replace(replace(lower(?), '!', '!!'), '%', '!%'), " +
                "'_', '!_') || '%') escape '!' or lower(\"path\") like ('%' || " +
                "replace(replace(replace(lower(?), '!', '!!'), '%', '!%'), " +
                "'_', '!_') || '%') escape '!')");
    }

    @Test
    void projectId() {
        assertConditionsForFields(GitRepoFilter.class, List.of("projectId"),
                NOT_DELETED,
                "\"project_id\" = ?");
    }

    @Test
    void instanceId() {
        assertConditionsForFields(GitRepoFilter.class, List.of("instanceId"),
                NOT_DELETED,
                "\"instance_id\" = ?");
    }

    @Test
    void path() {
        assertConditionsForFields(GitRepoFilter.class, List.of("path"),
                NOT_DELETED,
                "\"path\" = ?");
    }

    @Test
    void starredAndAccessBy() {
        assertConditionsForFields(GitRepoFilter.class, List.of("starred", "accessBy"),
                NOT_DELETED,
                "(\"git\".\"git_repo\".\"project_id\" in (select " +
                "\"iam\".\"project_member\".\"project_id\" from " +
                "\"iam\".\"project_member\" where " +
                "(\"iam\".\"project_member\".\"account_id\" = ? and " +
                "\"iam\".\"project_member\".\"project_id\" in (select " +
                "\"iam\".\"project\".\"id\" from \"iam\".\"project\" where " +
                "\"iam\".\"project\".\"deleted_at\" is null))) or " +
                "\"git\".\"git_repo\".\"project_id\" in (select " +
                "\"iam\".\"project\".\"id\" from \"iam\".\"project\" where " +
                "(\"iam\".\"project\".\"deleted_at\" is null and " +
                "\"iam\".\"project\".\"visibility\" in (?, ?))))",
                "\"git\".\"git_repo\".\"id\" in (select " +
                "\"git\".\"git_repo_star\".\"repo_id\" from \"git\".\"git_repo_star\" " +
                "where \"git\".\"git_repo_star\".\"account_id\" = ?)");
    }

    @Test
    void accessBy() {
        assertConditionsForFields(GitRepoFilter.class, List.of("accessBy"),
                NOT_DELETED,
                "(\"git\".\"git_repo\".\"project_id\" in (select " +
                "\"iam\".\"project_member\".\"project_id\" from " +
                "\"iam\".\"project_member\" where " +
                "(\"iam\".\"project_member\".\"account_id\" = ? and " +
                "\"iam\".\"project_member\".\"project_id\" in (select " +
                "\"iam\".\"project\".\"id\" from \"iam\".\"project\" where " +
                "\"iam\".\"project\".\"deleted_at\" is null))) or " +
                "\"git\".\"git_repo\".\"project_id\" in (select " +
                "\"iam\".\"project\".\"id\" from \"iam\".\"project\" where " +
                "(\"iam\".\"project\".\"deleted_at\" is null and " +
                "\"iam\".\"project\".\"visibility\" in (?, ?))))");
    }

    @Test
    void emptyValuesKeepDefaults() {
        assertNotDeletedByDefault(GitRepoFilter.class);
    }

    @Test
    void sortWhitelist() {
        assertSortWhitelist(GitRepoFilter.class);
    }
}
