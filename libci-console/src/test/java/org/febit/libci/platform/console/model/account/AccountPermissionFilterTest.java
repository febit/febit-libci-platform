/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.account;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertConditionsForFields;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertOnlyDefaultConditions;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertSortWhitelist;

class AccountPermissionFilterTest {

    @Test
    void accountId() {
        assertConditionsForFields(AccountPermissionFilter.class, List.of("accountId"),
                "\"account_id\" = ?");
    }

    @Test
    void code() {
        assertConditionsForFields(AccountPermissionFilter.class, List.of("code"),
                "\"code\" = ?");
    }

    @Test
    void emptyValuesKeepDefaults() {
        assertOnlyDefaultConditions(AccountPermissionFilter.class);
    }

    @Test
    void sortWhitelist() {
        assertSortWhitelist(AccountPermissionFilter.class);
    }
}
