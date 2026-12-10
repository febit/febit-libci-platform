/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.ci;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.febit.libci.platform.console.model.SearchFormFilterFixture.NOT_DELETED;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertConditionsForFields;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertNotDeletedByDefault;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertSortWhitelist;

class CiVariableFilterTest {

    @Test
    void scope() {
        assertConditionsForFields(CiVariableFilter.class, List.of("scope"),
                NOT_DELETED,
                "\"scope\" = ?");
    }

    @Test
    void projectId() {
        assertConditionsForFields(CiVariableFilter.class, List.of("projectId"),
                NOT_DELETED,
                "\"project_id\" = ?");
    }

    @Test
    void gitRepoId() {
        assertConditionsForFields(CiVariableFilter.class, List.of("gitRepoId"),
                NOT_DELETED,
                "\"git_repo_id\" = ?");
    }

    @Test
    void key() {
        assertConditionsForFields(CiVariableFilter.class, List.of("key"),
                NOT_DELETED,
                "\"key\" = ?");
    }

    @Test
    void namespace() {
        assertConditionsForFields(CiVariableFilter.class, List.of("namespace"),
                NOT_DELETED,
                "\"namespace\" = ?");
    }

    @Test
    void kind() {
        assertConditionsForFields(CiVariableFilter.class, List.of("kind"),
                NOT_DELETED,
                "\"kind\" = ?");
    }

    @Test
    void protected_() {
        assertConditionsForFields(CiVariableFilter.class, List.of("protected_"),
                NOT_DELETED,
                "\"protected\" = ?");
    }

    @Test
    void masked() {
        assertConditionsForFields(CiVariableFilter.class, List.of("masked"),
                NOT_DELETED,
                "\"masked\" = ?");
    }

    @Test
    void emptyValuesKeepDefaults() {
        assertNotDeletedByDefault(CiVariableFilter.class);
    }

    @Test
    void sortWhitelist() {
        assertSortWhitelist(CiVariableFilter.class);
    }
}
