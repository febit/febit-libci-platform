/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.job;

import org.junit.jupiter.api.Test;

import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertOnlyDefaultConditions;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertSortWhitelist;

class JobAdminFilterTest {

    @Test
    void emptyValuesKeepDefaults() {
        assertOnlyDefaultConditions(JobAdminFilter.class);
    }

    @Test
    void sortWhitelist() {
        assertSortWhitelist(JobAdminFilter.class);
    }
}
