/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.commit;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertConditionsForFields;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertOnlyDefaultConditions;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertSortWhitelist;

class GitCommitFilterTest {

    @Test
    void repoId() {
        assertConditionsForFields(GitCommitFilter.class, List.of("repoId"),
                "\"repo_id\" = ?");
    }

    @Test
    void emptyValuesKeepDefaults() {
        assertOnlyDefaultConditions(GitCommitFilter.class);
    }

    @Test
    void sortWhitelist() {
        assertSortWhitelist(GitCommitFilter.class);
    }
}
