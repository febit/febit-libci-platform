/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.ci;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.febit.libci.platform.console.model.SearchFormFilterFixture.NOT_DELETED;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertConditionsForFields;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertNotDeletedByDefault;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertSortWhitelist;

class CiVarNamespaceFilterTest {

    @Test
    void projectId() {
        assertConditionsForFields(CiVarNamespaceFilter.class, List.of("projectId"),
                NOT_DELETED,
                "\"project_id\" = ?");
    }

    @Test
    void name() {
        assertConditionsForFields(CiVarNamespaceFilter.class, List.of("name"),
                NOT_DELETED,
                "\"name\" = ?");
    }

    @Test
    void tier() {
        assertConditionsForFields(CiVarNamespaceFilter.class, List.of("tier"),
                NOT_DELETED,
                "\"tier\" = ?");
    }

    @Test
    void protected_() {
        assertConditionsForFields(CiVarNamespaceFilter.class, List.of("protected_"),
                NOT_DELETED,
                "\"protected\" = ?");
    }

    @Test
    void requireApproval() {
        assertConditionsForFields(CiVarNamespaceFilter.class, List.of("requireApproval"),
                NOT_DELETED,
                "\"require_approval\" = ?");
    }

    @Test
    void emptyValuesKeepDefaults() {
        assertNotDeletedByDefault(CiVarNamespaceFilter.class);
    }

    @Test
    void sortWhitelist() {
        assertSortWhitelist(CiVarNamespaceFilter.class);
    }
}
