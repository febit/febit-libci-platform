/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.pipeline;

import org.junit.jupiter.api.Test;

import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertOnlyDefaultConditions;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertSortWhitelist;

class PipelineAdminFilterTest {

    @Test
    void emptyValuesKeepDefaults() {
        assertOnlyDefaultConditions(PipelineAdminFilter.class);
    }

    @Test
    void sortWhitelist() {
        assertSortWhitelist(PipelineAdminFilter.class);
    }
}
