/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.git;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertConditionsForFields;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertOnlyDefaultConditions;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertSortWhitelist;

class GitEventLogFilterTest {

    @Test
    void webhookId() {
        assertConditionsForFields(GitEventLogFilter.class, List.of("webhookId"),
                "\"webhook_id\" = ?");
    }

    @Test
    void beforeId() {
        assertConditionsForFields(GitEventLogFilter.class, List.of("beforeId"),
                "\"id\" < cast(? as uuid)");
    }

    @Test
    void afterId() {
        assertConditionsForFields(GitEventLogFilter.class, List.of("afterId"),
                "\"id\" > cast(? as uuid)");
    }

    @Test
    void from() {
        assertConditionsForFields(GitEventLogFilter.class, List.of("from"),
                "\"log\".\"git_event_log\".\"id\" >= cast(? as uuid)");
    }

    @Test
    void to() {
        assertConditionsForFields(GitEventLogFilter.class, List.of("to"),
                "\"log\".\"git_event_log\".\"id\" < cast(? as uuid)");
    }

    @Test
    void emptyValuesKeepDefaults() {
        assertOnlyDefaultConditions(GitEventLogFilter.class);
    }

    @Test
    void sortWhitelist() {
        assertSortWhitelist(GitEventLogFilter.class);
    }
}
