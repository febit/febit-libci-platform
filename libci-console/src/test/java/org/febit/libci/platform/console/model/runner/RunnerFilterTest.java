/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.runner;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.febit.libci.platform.console.model.SearchFormFilterFixture.NOT_DEREGISTERED;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertConditionsForFields;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertNotDeregisteredByDefault;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertSortWhitelist;

class RunnerFilterTest {

    @Test
    void q() {
        assertConditionsForFields(RunnerFilter.class, List.of("q"),
                NOT_DEREGISTERED,
                "(lower(\"name\") like ('%' || " +
                "replace(replace(replace(lower(?), '!', '!!'), '%', '!%'), " +
                "'_', '!_') || '%') escape '!' or lower(\"description\") like " +
                "('%' || replace(replace(replace(lower(?), '!', '!!'), '%', " +
                "'!%'), '_', '!_') || '%') escape '!')");
    }

    @Test
    void systemId() {
        assertConditionsForFields(RunnerFilter.class, List.of("systemId"),
                NOT_DEREGISTERED,
                "\"system_id\" = ?");
    }

    @Test
    void scope() {
        assertConditionsForFields(RunnerFilter.class, List.of("scope"),
                NOT_DEREGISTERED,
                "\"scope\" = ?");
    }

    @Test
    void projectId() {
        assertConditionsForFields(RunnerFilter.class, List.of("projectId"),
                NOT_DEREGISTERED,
                "\"project_id\" = ?");
    }

    @Test
    void gitRepoId() {
        assertConditionsForFields(RunnerFilter.class, List.of("gitRepoId"),
                NOT_DEREGISTERED,
                "\"git_repo_id\" = ?");
    }

    @Test
    void accessLevel() {
        assertConditionsForFields(RunnerFilter.class, List.of("accessLevel"),
                NOT_DEREGISTERED,
                "\"access_level\" = ?");
    }

    @Test
    void locked() {
        assertConditionsForFields(RunnerFilter.class, List.of("locked"),
                NOT_DEREGISTERED,
                "\"locked\" = ?");
    }

    @Test
    void runUntagged() {
        assertConditionsForFields(RunnerFilter.class, List.of("runUntagged"),
                NOT_DEREGISTERED,
                "\"run_untagged\" = ?");
    }

    @Test
    void enabled() {
        assertConditionsForFields(RunnerFilter.class, List.of("enabled"),
                NOT_DEREGISTERED,
                "\"enabled\" = ?");
    }

    @Test
    void emptyValuesKeepDefaults() {
        assertNotDeregisteredByDefault(RunnerFilter.class);
    }

    @Test
    void sortWhitelist() {
        assertSortWhitelist(RunnerFilter.class);
    }
}
