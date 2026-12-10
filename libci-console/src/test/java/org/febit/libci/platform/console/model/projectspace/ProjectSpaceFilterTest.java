/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.projectspace;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.febit.libci.platform.console.model.SearchFormFilterFixture.NOT_DELETED;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertConditionsForFields;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertNotDeletedByDefault;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertSortWhitelist;

class ProjectSpaceFilterTest {

    @Test
    void q() {
        assertConditionsForFields(ProjectSpaceFilter.class, List.of("q"),
                NOT_DELETED,
                "lower(\"name\") like ('%' || replace(replace(replace(lower(?), " +
                "'!', '!!'), '%', '!%'), '_', '!_') || '%') escape '!'");
    }

    @Test
    void parentId() {
        assertConditionsForFields(ProjectSpaceFilter.class, List.of("parentId"),
                NOT_DELETED,
                "\"parent_id\" = ?");
    }

    @Test
    void path() {
        assertConditionsForFields(ProjectSpaceFilter.class, List.of("path"),
                NOT_DELETED,
                "\"path\" = ?");
    }

    @Test
    void visibilities() {
        assertConditionsForFields(ProjectSpaceFilter.class, List.of("visibilities"),
                NOT_DELETED,
                "\"visibility\" in (?)");
    }

    @Test
    void fullPath() {
        assertConditionsForFields(ProjectSpaceFilter.class, List.of("fullPath"),
                NOT_DELETED,
                "\"full_path\" = ?");
    }

    @Test
    void accessBy() {
        assertConditionsForFields(ProjectSpaceFilter.class, List.of("accessBy"),
                NOT_DELETED,
                "(\"iam\".\"project_space\".\"visibility\" in (?, ?) or " +
                "\"iam\".\"project_space\".\"id\" in (select " +
                "\"iam\".\"project_space_member\".\"space_id\" from " +
                "\"iam\".\"project_space_member\" where " +
                "\"iam\".\"project_space_member\".\"account_id\" = ?))");
    }

    @Test
    void emptyValuesKeepDefaults() {
        assertNotDeletedByDefault(ProjectSpaceFilter.class);
    }

    @Test
    void sortWhitelist() {
        assertSortWhitelist(ProjectSpaceFilter.class);
    }
}
