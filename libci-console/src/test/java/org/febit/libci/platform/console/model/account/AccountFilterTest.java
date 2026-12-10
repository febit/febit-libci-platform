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

class AccountFilterTest {

    @Test
    void q() {
        assertConditionsForFields(AccountFilter.class, List.of("q"),
                NOT_DELETED,
                "(lower(\"username\") like ('%' || " +
                "replace(replace(replace(lower(?), '!', '!!'), '%', '!%'), " +
                "'_', '!_') || '%') escape '!' or lower(\"display_name\") like " +
                "('%' || replace(replace(replace(lower(?), '!', '!!'), '%', " +
                "'!%'), '_', '!_') || '%') escape '!')");
    }

    @Test
    void kind() {
        assertConditionsForFields(AccountFilter.class, List.of("kind"),
                NOT_DELETED,
                "\"kind\" = ?");
    }

    @Test
    void username() {
        assertConditionsForFields(AccountFilter.class, List.of("username"),
                NOT_DELETED,
                "\"username\" = ?");
    }

    @Test
    void status() {
        assertConditionsForFields(AccountFilter.class, List.of("status"),
                NOT_DELETED,
                "\"status\" = ?");
    }

    @Test
    void emptyValuesKeepDefaults() {
        assertNotDeletedByDefault(AccountFilter.class);
    }

    @Test
    void sortWhitelist() {
        assertSortWhitelist(AccountFilter.class);
    }
}
