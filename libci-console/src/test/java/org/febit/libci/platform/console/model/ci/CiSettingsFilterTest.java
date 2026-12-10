/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.ci;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertConditionsForFields;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertOnlyDefaultConditions;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertSortWhitelist;

class CiSettingsFilterTest {

    @Test
    void gitRepoId() {
        assertConditionsForFields(CiSettingsFilter.class, List.of("gitRepoId"),
                "\"git_repo_id\" = ?");
    }

    @Test
    void keys() {
        assertConditionsForFields(CiSettingsFilter.class, List.of("keys"),
                "\"key\" in (?)");
    }

    @Test
    void projectId() {
        assertConditionsForFields(CiSettingsFilter.class, List.of("projectId"),
                "\"project_id\" = ?");
    }

    @Test
    void emptyValuesKeepDefaults() {
        assertOnlyDefaultConditions(CiSettingsFilter.class);
    }

    @Test
    void sortWhitelist() {
        assertSortWhitelist(CiSettingsFilter.class);
    }
}
