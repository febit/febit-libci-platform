/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.account;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.febit.libci.platform.console.model.SearchFormFilterFixture.NOT_DELETED;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertConditionsForFields;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertNotDeletedByDefault;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertSortWhitelist;

class AccountAdminFilterTest {

    @Test
    void q() {
        assertConditionsForFields(AccountAdminFilter.class, List.of("q"),
                NOT_DELETED,
                "(lower(\"username\") like ('%' || " +
                "replace(replace(replace(lower(?), '!', '!!'), '%', '!%'), " +
                "'_', '!_') || '%') escape '!' or lower(\"display_name\") like " +
                "('%' || replace(replace(replace(lower(?), '!', '!!'), '%', " +
                "'!%'), '_', '!_') || '%') escape '!')");
    }

    @Test
    void kind() {
        assertConditionsForFields(AccountAdminFilter.class, List.of("kind"),
                NOT_DELETED,
                "\"kind\" = ?");
    }

    @Test
    void username() {
        assertConditionsForFields(AccountAdminFilter.class, List.of("username"),
                NOT_DELETED,
                "\"username\" = ?");
    }

    @Test
    void status() {
        assertConditionsForFields(AccountAdminFilter.class, List.of("status"),
                NOT_DELETED,
                "\"status\" = ?");
    }

    @Test
    void emptyValuesKeepDefaults() {
        assertNotDeletedByDefault(AccountAdminFilter.class);
    }

    @Test
    void sortWhitelist() {
        assertSortWhitelist(AccountAdminFilter.class);
    }
}
