/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.git;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.febit.libci.platform.console.model.SearchFormFilterFixture.NOT_DELETED;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertConditionsForFields;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertNotDeletedByDefault;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertSortWhitelist;

class GitWebhookFilterTest {

    @Test
    void q() {
        assertConditionsForFields(GitWebhookFilter.class, List.of("q"),
                "lower(\"name\") like ('%' || replace(replace(replace(lower(?), " +
                "'!', '!!'), '%', '!%'), '_', '!_') || '%') escape '!'",
                NOT_DELETED);
    }

    @Test
    void repoId() {
        assertConditionsForFields(GitWebhookFilter.class, List.of("repoId"),
                "\"repo_id\" = ?",
                NOT_DELETED);
    }

    @Test
    void emptyValuesKeepDefaults() {
        assertNotDeletedByDefault(GitWebhookFilter.class);
    }

    @Test
    void sortWhitelist() {
        assertSortWhitelist(GitWebhookFilter.class);
    }
}
