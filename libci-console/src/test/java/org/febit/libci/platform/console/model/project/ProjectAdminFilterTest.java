/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.project;

import org.junit.jupiter.api.Test;

import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertNotDeletedByDefault;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertSortWhitelist;

class ProjectAdminFilterTest {

    @Test
    void emptyValuesKeepDefaults() {
        assertNotDeletedByDefault(ProjectAdminFilter.class);
    }

    @Test
    void sortWhitelist() {
        assertSortWhitelist(ProjectAdminFilter.class);
    }
}
