/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.impl.DSL;

import org.febit.libci.platform.common.domain.access.Visibility;
import org.febit.libci.platform.jmodel.table.TProject;
import org.febit.libci.platform.jmodel.table.TProjectMember;

import lombok.experimental.UtilityClass;

@UtilityClass
public class Sql {

    /**
     * A soft-deleted project grants nothing: neither the public-visibility branch nor the membership branch may
     * resurrect it, otherwise its resources stay listed while the project itself is gone from every project list.
     */
    public static Condition hasProjectAccess(DSLContext dsl, Field<Long> projectId, Long accessBy) {
        var member = TProjectMember.PROJECT_MEMBER;
        var project = TProject.PROJECT;
        return DSL.or(
                projectId.in(
                        dsl.select(member.PROJECT_ID)
                                .from(member)
                                .where(member.ACCOUNT_ID.eq(accessBy))
                                .and(member.PROJECT_ID.in(
                                        dsl.select(project.ID)
                                                .from(project)
                                                .where(project.DELETED_AT.isNull())
                                ))
                ),
                projectId.in(
                        dsl.select(project.ID)
                                .from(project)
                                .where(project.DELETED_AT.isNull())
                                .and(project.VISIBILITY.in(
                                        Visibility.PUBLIC,
                                        Visibility.INTERNAL
                                ))
                )
        );
    }

    public static Field<Integer> nextApplied(Field<Integer> version) {
        return DSL.case_()
                .when(DSL.abs(version).eq(Integer.MAX_VALUE), 1)
                .otherwise(DSL.abs(version).plus(1));
    }

    public static Field<Integer> nextDeleted(Field<Integer> version) {
        return DSL.case_()
                .when(DSL.abs(version).eq(Integer.MAX_VALUE), -1)
                .otherwise(DSL.abs(version).plus(1).neg());
    }
}
