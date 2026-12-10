/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.activity;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertConditionsForFields;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertOnlyDefaultConditions;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertSortWhitelist;

class ProjectActivityFilterTest {

    @Test
    void projectId() {
        assertConditionsForFields(ProjectActivityFilter.class, List.of("projectId"),
                "\"project_id\" = ?");
    }

    @Test
    void types() {
        assertConditionsForFields(ProjectActivityFilter.class, List.of("types"),
                "\"type\" in (?)");
    }

    @Test
    void actorTypes() {
        assertConditionsForFields(ProjectActivityFilter.class, List.of("actorTypes"),
                "\"actor_type\" in (?)");
    }

    @Test
    void severities() {
        assertConditionsForFields(ProjectActivityFilter.class, List.of("severities"),
                "\"severity\" in (?)");
    }

    @Test
    void objectTypes() {
        assertConditionsForFields(ProjectActivityFilter.class, List.of("objectTypes"),
                "\"object_type\" in (?)");
    }

    @Test
    void actions() {
        assertConditionsForFields(ProjectActivityFilter.class, List.of("actions"),
                "\"action\" in (?)");
    }

    @Test
    void outcomes() {
        assertConditionsForFields(ProjectActivityFilter.class, List.of("outcomes"),
                "\"outcome\" in (?)");
    }

    @Test
    void beforeId() {
        assertConditionsForFields(ProjectActivityFilter.class, List.of("beforeId"),
                "\"id\" < cast(? as uuid)");
    }

    @Test
    void afterId() {
        assertConditionsForFields(ProjectActivityFilter.class, List.of("afterId"),
                "\"id\" > cast(? as uuid)");
    }

    @Test
    void from() {
        assertConditionsForFields(ProjectActivityFilter.class, List.of("from"),
                "\"log\".\"project_activity\".\"id\" >= cast(? as uuid)");
    }

    @Test
    void to() {
        assertConditionsForFields(ProjectActivityFilter.class, List.of("to"),
                "\"log\".\"project_activity\".\"id\" < cast(? as uuid)");
    }

    @Test
    void emptyValuesKeepDefaults() {
        assertOnlyDefaultConditions(ProjectActivityFilter.class);
    }

    @Test
    void sortWhitelist() {
        assertSortWhitelist(ProjectActivityFilter.class);
    }
}
