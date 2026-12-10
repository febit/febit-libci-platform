/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.project;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertConditionsForFields;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertOnlyDefaultConditions;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertSortWhitelist;

class ProjectMemberFilterTest {

    @Test
    void projectId() {
        assertConditionsForFields(ProjectMemberFilter.class, List.of("projectId"),
                "\"project_id\" = ?");
    }

    @Test
    void accountId() {
        assertConditionsForFields(ProjectMemberFilter.class, List.of("accountId"),
                "\"account_id\" = ?");
    }

    @Test
    void roles() {
        assertConditionsForFields(ProjectMemberFilter.class, List.of("roles"),
                "(\"iam\".\"project_member\".\"roles\" @> cast(? as jsonb)::jsonb)");
    }

    @Test
    void emptyValuesKeepDefaults() {
        assertOnlyDefaultConditions(ProjectMemberFilter.class);
    }

    @Test
    void sortWhitelist() {
        assertSortWhitelist(ProjectMemberFilter.class);
    }
}
