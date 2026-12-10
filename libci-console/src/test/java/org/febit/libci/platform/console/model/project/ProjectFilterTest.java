/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.project;

import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.NOT_DELETED;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertConditionsForFields;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertNotDeletedByDefault;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertSortWhitelist;

class ProjectFilterTest {

    private static List<Condition> apply(ProjectFilter filter) {
        DSLContext dsl = DSL.using(SQLDialect.POSTGRES);
        List<Condition> out = new ArrayList<>();
        filter.apply(dsl, out::add);
        return out;
    }

    @Test
    void noConditionsWithoutAccessBy() {
        assertThat(apply(new ProjectFilter())).isEmpty();
    }

    @Test
    void accessByContributesExactlyOneCondition() {
        var filter = new ProjectFilter();
        filter.setAccessBy(7L);
        assertThat(apply(filter)).hasSize(1);
    }

    @Test
    void starredAddsExactlyOneMoreConditionOnlyWhenAccessByPresent() {
        var base = new ProjectFilter();
        base.setAccessBy(7L);
        int baseCount = apply(base).size();

        var starredWithoutAccess = new ProjectFilter();
        starredWithoutAccess.setStarred(true);
        assertThat(apply(starredWithoutAccess)).isEmpty();

        var starredWithAccess = new ProjectFilter();
        starredWithAccess.setAccessBy(7L);
        starredWithAccess.setStarred(true);
        // The starred sub-query adds exactly one condition on top of the accessBy baseline,
        // decoupled from how many conditions accessBy itself contributes.
        assertThat(apply(starredWithAccess)).hasSize(baseCount + 1);
    }

    @Test
    void q() {
        assertConditionsForFields(ProjectFilter.class, List.of("q"),
                NOT_DELETED,
                "(lower(\"name\") like ('%' || " +
                "replace(replace(replace(lower(?), '!', '!!'), '%', '!%'), " +
                "'_', '!_') || '%') escape '!' or lower(\"description\") like " +
                "('%' || replace(replace(replace(lower(?), '!', '!!'), '%', " +
                "'!%'), '_', '!_') || '%') escape '!')");
    }

    @Test
    void spaceId() {
        assertConditionsForFields(ProjectFilter.class, List.of("spaceId"),
                NOT_DELETED,
                "\"space_id\" = ?");
    }

    @Test
    void spaceIds() {
        assertConditionsForFields(ProjectFilter.class, List.of("spaceIds"),
                NOT_DELETED,
                "\"space_id\" in (?)");
    }

    @Test
    void path() {
        assertConditionsForFields(ProjectFilter.class, List.of("path"),
                NOT_DELETED,
                "\"path\" = ?");
    }

    @Test
    void visibilities() {
        assertConditionsForFields(ProjectFilter.class, List.of("visibilities"),
                NOT_DELETED,
                "\"visibility\" in (?)");
    }

    @Test
    void fullPath() {
        assertConditionsForFields(ProjectFilter.class, List.of("fullPath"),
                NOT_DELETED,
                "\"full_path\" = ?");
    }

    @Test
    void starredAndAccessBy() {
        assertConditionsForFields(ProjectFilter.class, List.of("starred", "accessBy"),
                NOT_DELETED,
                "(\"iam\".\"project\".\"id\" in (select " +
                "\"iam\".\"project_member\".\"project_id\" from " +
                "\"iam\".\"project_member\" where " +
                "(\"iam\".\"project_member\".\"account_id\" = ? and " +
                "\"iam\".\"project_member\".\"project_id\" in (select " +
                "\"iam\".\"project\".\"id\" from \"iam\".\"project\" where " +
                "\"iam\".\"project\".\"deleted_at\" is null))) or " +
                "\"iam\".\"project\".\"id\" in (select \"iam\".\"project\".\"id\" from " +
                "\"iam\".\"project\" where (\"iam\".\"project\".\"deleted_at\" is null " +
                "and \"iam\".\"project\".\"visibility\" in (?, ?))))",
                "\"iam\".\"project\".\"id\" in (select " +
                "\"iam\".\"project_star\".\"project_id\" from \"iam\".\"project_star\" " +
                "where \"iam\".\"project_star\".\"account_id\" = ?)");
    }

    @Test
    void accessBy() {
        assertConditionsForFields(ProjectFilter.class, List.of("accessBy"),
                NOT_DELETED,
                "(\"iam\".\"project\".\"id\" in (select " +
                "\"iam\".\"project_member\".\"project_id\" from " +
                "\"iam\".\"project_member\" where " +
                "(\"iam\".\"project_member\".\"account_id\" = ? and " +
                "\"iam\".\"project_member\".\"project_id\" in (select " +
                "\"iam\".\"project\".\"id\" from \"iam\".\"project\" where " +
                "\"iam\".\"project\".\"deleted_at\" is null))) or " +
                "\"iam\".\"project\".\"id\" in (select \"iam\".\"project\".\"id\" from " +
                "\"iam\".\"project\" where (\"iam\".\"project\".\"deleted_at\" is null " +
                "and \"iam\".\"project\".\"visibility\" in (?, ?))))");
    }

    @Test
    void emptyValuesKeepDefaults() {
        assertNotDeletedByDefault(ProjectFilter.class);
    }

    @Test
    void sortWhitelist() {
        assertSortWhitelist(ProjectFilter.class);
    }
}
