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

class GitInstanceFilterTest {

    @Test
    void q() {
        assertConditionsForFields(GitInstanceFilter.class, List.of("q"),
                NOT_DELETED,
                "(lower(\"slug\") like ('%' || " +
                "replace(replace(replace(lower(?), '!', '!!'), '%', '!%'), " +
                "'_', '!_') || '%') escape '!' or lower(\"name\") like ('%' || " +
                "replace(replace(replace(lower(?), '!', '!!'), '%', '!%'), " +
                "'_', '!_') || '%') escape '!' or lower(\"description\") like " +
                "('%' || replace(replace(replace(lower(?), '!', '!!'), '%', " +
                "'!%'), '_', '!_') || '%') escape '!')");
    }

    @Test
    void slug() {
        assertConditionsForFields(GitInstanceFilter.class, List.of("slug"),
                NOT_DELETED,
                "\"slug\" = ?");
    }

    @Test
    void enabled() {
        assertConditionsForFields(GitInstanceFilter.class, List.of("enabled"),
                NOT_DELETED,
                "\"enabled\" = ?");
    }

    @Test
    void kind() {
        assertConditionsForFields(GitInstanceFilter.class, List.of("kind"),
                NOT_DELETED,
                "\"kind\" = ?");
    }

    @Test
    void name() {
        assertConditionsForFields(GitInstanceFilter.class, List.of("name"),
                NOT_DELETED,
                "\"name\" = ?");
    }

    @Test
    void cmdbUid() {
        assertConditionsForFields(GitInstanceFilter.class, List.of("cmdbUid"),
                NOT_DELETED,
                "\"cmdb_uid\" = ?");
    }

    @Test
    void emptyValuesKeepDefaults() {
        assertNotDeletedByDefault(GitInstanceFilter.class);
    }

    @Test
    void sortWhitelist() {
        assertSortWhitelist(GitInstanceFilter.class);
    }
}
