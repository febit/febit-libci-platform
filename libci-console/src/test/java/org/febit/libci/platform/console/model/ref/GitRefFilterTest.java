/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.ref;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertConditionsForFields;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertOnlyDefaultConditions;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertSortWhitelist;

class GitRefFilterTest {

    @Test
    void repoId() {
        assertConditionsForFields(GitRefFilter.class, List.of("repoId"),
                "\"repo_id\" = ?");
    }

    @Test
    void kind() {
        assertConditionsForFields(GitRefFilter.class, List.of("kind"),
                "\"kind\" = ?");
    }

    @Test
    void q() {
        assertConditionsForFields(GitRefFilter.class, List.of("q"),
                "lower(\"name\") like ('%' || replace(replace(replace(lower(?), " +
                "'!', '!!'), '%', '!%'), '_', '!_') || '%') escape '!'");
    }

    @Test
    void emptyValuesKeepDefaults() {
        assertOnlyDefaultConditions(GitRefFilter.class);
    }

    @Test
    void sortWhitelist() {
        assertSortWhitelist(GitRefFilter.class);
    }
}
