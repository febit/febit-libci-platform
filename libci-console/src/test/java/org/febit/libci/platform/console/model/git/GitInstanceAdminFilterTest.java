/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.git;

import org.junit.jupiter.api.Test;

import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertNotDeletedByDefault;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertSortWhitelist;

class GitInstanceAdminFilterTest {

    @Test
    void emptyValuesKeepDefaults() {
        assertNotDeletedByDefault(GitInstanceAdminFilter.class);
    }

    @Test
    void sortWhitelist() {
        assertSortWhitelist(GitInstanceAdminFilter.class);
    }
}
