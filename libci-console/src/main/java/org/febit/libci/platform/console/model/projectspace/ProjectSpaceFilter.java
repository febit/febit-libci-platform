/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.projectspace;

import org.febit.common.jooq.SearchForm;
import org.febit.common.jooq.annotation.*;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.impl.DSL;

import org.febit.libci.platform.common.domain.access.Visibility;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.validation.Slug;
import org.febit.libci.platform.jmodel.table.TProjectSpace;
import org.febit.libci.platform.jmodel.table.TProjectSpaceMember;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

@lombok.Getter
@lombok.Setter
@OrderMappingBy(ProjectSpaceOrderMapping.class)
public class ProjectSpaceFilter implements SearchForm {

    @Nullable
    @Hidden
    @IsNotNull(TProjectSpace.Columns.DELETED_AT)
    private final Boolean isDeleted = Boolean.FALSE;

    @Nullable
    @Keyword(value = {
            TProjectSpace.Columns.NAME,
    }, ignoreCase = true)
    @Size(max = 240)
    private String q;

    @Nullable
    @EcmaSafeId
    @Equals(TProjectSpace.Columns.PARENT_ID)
    private Long parentId;

    @Nullable
    @Slug
    @Equals(TProjectSpace.Columns.PATH)
    private String path;

    @Nullable
    @In(TProjectSpace.Columns.VISIBILITY)
    private List<Visibility> visibilities;

    @Nullable
    @Size(max = 240)
    @Equals(TProjectSpace.Columns.FULL_PATH)
    private String fullPath;

    @Nullable
    @Hidden
    private Long accessBy;

    @Override
    public void apply(DSLContext dsl, Consumer<Condition> consumer) {
        applyAccessBy(dsl, consumer);
    }

    private void applyAccessBy(DSLContext dsl, Consumer<Condition> consumer) {
        if (accessBy == null) {
            return;
        }
        var space = TProjectSpace.PROJECT_SPACE;
        var member = TProjectSpaceMember.PROJECT_SPACE_MEMBER;
        consumer.accept(DSL.or(
                space.VISIBILITY.in(
                        Visibility.PUBLIC,
                        Visibility.INTERNAL
                ),
                space.ID.in(dsl.select(member.SPACE_ID)
                        .from(member)
                        .where(member.ACCOUNT_ID.eq(accessBy))
                )
        ));
    }

}
