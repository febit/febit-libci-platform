/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.project;

import org.febit.common.jooq.SearchForm;
import org.febit.common.jooq.annotation.*;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.JSONB;
import org.jooq.impl.DSL;

import org.febit.libci.platform.common.domain.access.ProjectRole;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.jmodel.table.TProjectMember;

import io.swagger.v3.oas.annotations.media.Schema;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

@lombok.Getter
@lombok.Setter
@OrderMappingBy(ProjectMemberOrderMapping.class)
public class ProjectMemberFilter implements SearchForm {

    @Nullable
    @Equals(TProjectMember.Columns.PROJECT_ID)
    @EcmaSafeId
    private Long projectId;

    @Nullable
    @Equals(TProjectMember.Columns.ACCOUNT_ID)
    @EcmaSafeId
    private Long accountId;

    @Schema(description = "Members holding any of the given roles")
    @Nullable
    private Set<ProjectRole> roles;

    private static String toJsonArray(Collection<ProjectRole> roles) {
        return roles.stream()
                .map(r -> "\"" + r.getValue() + "\"")
                .collect(Collectors.joining(", ", "[", "]"));
    }

    @Override
    public void apply(DSLContext dsl, Consumer<Condition> consumer) {
        if (roles == null || roles.isEmpty()) {
            return;
        }
        consumer.accept(DSL.condition(
                "{0} @> {1}::jsonb",
                TProjectMember.PROJECT_MEMBER.ROLES,
                JSONB.valueOf(toJsonArray(roles))
        ));
    }
}
