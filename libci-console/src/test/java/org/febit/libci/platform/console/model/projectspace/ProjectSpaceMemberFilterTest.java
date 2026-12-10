/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.projectspace;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertConditionsForFields;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertOnlyDefaultConditions;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertSortWhitelist;

class ProjectSpaceMemberFilterTest {

    @Test
    void q() {
        assertConditionsForFields(ProjectSpaceMemberFilter.class, List.of("q"),
                "\"iam\".\"project_space_member\".\"account_id\" in (select " +
                "\"iam\".\"account\".\"id\" from \"iam\".\"account\" where " +
                "lower(\"iam\".\"account\".\"username\") like ('%' || " +
                "replace(replace(replace(lower(?), '!', '!!'), '%', '!%'), " +
                "'_', '!_') || '%') escape '!')");
    }

    @Test
    void spaceId() {
        assertConditionsForFields(ProjectSpaceMemberFilter.class, List.of("spaceId"),
                "\"space_id\" = ?");
    }

    @Test
    void accountId() {
        assertConditionsForFields(ProjectSpaceMemberFilter.class, List.of("accountId"),
                "\"account_id\" = ?");
    }

    @Test
    void roles() {
        assertConditionsForFields(ProjectSpaceMemberFilter.class, List.of("roles"),
                "\"role\" in (?)");
    }

    @Test
    void emptyValuesKeepDefaults() {
        assertOnlyDefaultConditions(ProjectSpaceMemberFilter.class);
    }

    @Test
    void sortWhitelist() {
        assertSortWhitelist(ProjectSpaceMemberFilter.class);
    }
}
