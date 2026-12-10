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

import org.febit.libci.platform.common.domain.access.Visibility;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.validation.FieldLimits;
import org.febit.libci.platform.common.validation.Slug;
import org.febit.libci.platform.console.repository.dao.Sql;
import org.febit.libci.platform.jmodel.table.TProject;
import org.febit.libci.platform.jmodel.table.TProjectStar;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

@lombok.Getter
@lombok.Setter
@OrderMappingBy(ProjectOrderMapping.class)
public class ProjectFilter implements SearchForm {

    @Nullable
    @Hidden
    @IsNotNull(TProject.Columns.DELETED_AT)
    private final Boolean isDeleted = Boolean.FALSE;

    @Nullable
    @Keyword(value = {
            TProject.Columns.NAME,
            TProject.Columns.DESCRIPTION,
    }, ignoreCase = true)
    @Size(max = FieldLimits.MAX_DESC_LENGTH)
    private String q;

    @Nullable
    @EcmaSafeId
    @Equals(TProject.Columns.SPACE_ID)
    private Long spaceId;

    @Nullable
    @In(TProject.Columns.SPACE_ID)
    private List<@EcmaSafeId Long> spaceIds;

    @Nullable
    @Slug
    @Equals(TProject.Columns.PATH)
    private String path;

    @Nullable
    @In(TProject.Columns.VISIBILITY)
    private List<Visibility> visibilities;

    @Nullable
    @Size(max = 240)
    @Equals(TProject.Columns.FULL_PATH)
    private String fullPath;

    @Nullable
    @Hidden
    private Boolean starred;

    @Nullable
    @Hidden
    private Long accessBy;

    @Override
    public void apply(DSLContext dsl, Consumer<Condition> consumer) {
        applyAccessBy(dsl, consumer);
        applyStarred(dsl, consumer);
    }

    private void applyAccessBy(DSLContext dsl, Consumer<Condition> consumer) {
        if (accessBy == null) {
            return;
        }
        consumer.accept(Sql.hasProjectAccess(dsl, TProject.PROJECT.ID, accessBy));
    }

    private void applyStarred(DSLContext dsl, Consumer<Condition> consumer) {
        if (starred == null || !starred || accessBy == null) {
            return;
        }
        var project = TProject.PROJECT;
        var star = TProjectStar.PROJECT_STAR;
        consumer.accept(project.ID.in(dsl.select(star.PROJECT_ID)
                .from(star)
                .where(star.ACCOUNT_ID.eq(accessBy))
        ));
    }

}
