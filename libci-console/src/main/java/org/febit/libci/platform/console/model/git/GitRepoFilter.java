/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.git;

import org.febit.common.jooq.SearchForm;
import org.febit.common.jooq.annotation.*;
import org.jooq.Condition;
import org.jooq.DSLContext;

import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.validation.FieldLimits;
import org.febit.libci.platform.console.repository.dao.Sql;
import org.febit.libci.platform.jmodel.table.TGitRepo;
import org.febit.libci.platform.jmodel.table.TGitRepoStar;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

@lombok.Getter
@lombok.Setter
@OrderMappingBy(GitRepoOrderMapping.class)
public class GitRepoFilter implements SearchForm {

    @Nullable
    @Hidden
    @IsNotNull(TGitRepo.Columns.DELETED_AT)
    private final Boolean isDeleted = Boolean.FALSE;

    @Nullable
    @Size(max = 240)
    @Keyword(value = {
            TGitRepo.Columns.NAME,
            TGitRepo.Columns.PATH,
    }, ignoreCase = true)
    private String q;

    @Nullable
    @EcmaSafeId
    @Equals(TGitRepo.Columns.PROJECT_ID)
    private Long projectId;

    @Nullable
    @EcmaSafeId
    @Equals(TGitRepo.Columns.INSTANCE_ID)
    private Long instanceId;

    @Nullable
    @Size(max = FieldLimits.MAX_SLUG_LENGTH)
    @Equals(TGitRepo.Columns.PATH)
    private String path;

    @Nullable
    @Equals(TGitRepo.Columns.ARCHIVED)
    private Boolean archived;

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
        consumer.accept(Sql.hasProjectAccess(dsl, TGitRepo.GIT_REPO.PROJECT_ID, accessBy));
    }

    private void applyStarred(DSLContext dsl, Consumer<Condition> consumer) {
        if (starred == null || !starred || accessBy == null) {
            return;
        }
        var repo = TGitRepo.GIT_REPO;
        var star = TGitRepoStar.GIT_REPO_STAR;
        consumer.accept(repo.ID.in(dsl.select(star.REPO_ID)
                .from(star)
                .where(star.ACCOUNT_ID.eq(accessBy))
        ));
    }

}
