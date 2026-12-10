/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.audit;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertConditionsForFields;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertOnlyDefaultConditions;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertSortWhitelist;

class SysAuditFilterTest {

    @Test
    void types() {
        assertConditionsForFields(SysAuditFilter.class, List.of("types"),
                "\"type\" in (?)");
    }

    @Test
    void actorTypes() {
        assertConditionsForFields(SysAuditFilter.class, List.of("actorTypes"),
                "\"actor_type\" in (?)");
    }

    @Test
    void severities() {
        assertConditionsForFields(SysAuditFilter.class, List.of("severities"),
                "\"severity\" in (?)");
    }

    @Test
    void objectTypes() {
        assertConditionsForFields(SysAuditFilter.class, List.of("objectTypes"),
                "\"object_type\" in (?)");
    }

    @Test
    void actions() {
        assertConditionsForFields(SysAuditFilter.class, List.of("actions"),
                "\"action\" in (?)");
    }

    @Test
    void outcomes() {
        assertConditionsForFields(SysAuditFilter.class, List.of("outcomes"),
                "\"outcome\" in (?)");
    }

    @Test
    void objectId() {
        assertConditionsForFields(SysAuditFilter.class, List.of("objectId"),
                "\"object_id\" = ?");
    }

    @Test
    void beforeId() {
        assertConditionsForFields(SysAuditFilter.class, List.of("beforeId"),
                "\"id\" < cast(? as uuid)");
    }

    @Test
    void afterId() {
        assertConditionsForFields(SysAuditFilter.class, List.of("afterId"),
                "\"id\" > cast(? as uuid)");
    }

    @Test
    void from() {
        assertConditionsForFields(SysAuditFilter.class, List.of("from"),
                "\"log\".\"sys_audit\".\"id\" >= cast(? as uuid)");
    }

    @Test
    void to() {
        assertConditionsForFields(SysAuditFilter.class, List.of("to"),
                "\"log\".\"sys_audit\".\"id\" < cast(? as uuid)");
    }

    @Test
    void emptyValuesKeepDefaults() {
        assertOnlyDefaultConditions(SysAuditFilter.class);
    }

    @Test
    void sortWhitelist() {
        assertSortWhitelist(SysAuditFilter.class);
    }
}
