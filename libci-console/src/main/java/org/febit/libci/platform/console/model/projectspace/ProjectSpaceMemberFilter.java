/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.projectspace;

import org.apache.commons.lang3.StringUtils;
import org.febit.boot.validation.EachSize;
import org.febit.common.jooq.SearchForm;
import org.febit.common.jooq.annotation.*;
import org.jooq.Condition;
import org.jooq.DSLContext;

import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.jmodel.table.TAccount;
import org.febit.libci.platform.jmodel.table.TProjectSpaceMember;

import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

@lombok.Getter
@lombok.Setter
@OrderMappingBy(ProjectSpaceMemberOrderMapping.class)
public class ProjectSpaceMemberFilter implements SearchForm {

    @Nullable
    @Size(max = 240)
    private String q;

    @Nullable
    @Equals(TProjectSpaceMember.Columns.SPACE_ID)
    @EcmaSafeId
    private Long spaceId;

    @Nullable
    @Equals(TProjectSpaceMember.Columns.ACCOUNT_ID)
    @EcmaSafeId
    private Long accountId;

    @Nullable
    @EachSize(max = 64)
    @In(TProjectSpaceMember.Columns.ROLE)
    private List<String> roles;

    @Override
    public void apply(DSLContext dsl, Consumer<Condition> consumer) {
        applyQ(dsl, consumer);
    }

    private void applyQ(DSLContext dsl, Consumer<Condition> consumer) {
        if (StringUtils.isBlank(q)) {
            return;
        }
        q = q.trim();
        var t = TProjectSpaceMember.PROJECT_SPACE_MEMBER;
        var account = TAccount.ACCOUNT;
        consumer.accept(t.ACCOUNT_ID.in(
                dsl.select(account.ID)
                        .from(account)
                        .where(account.USERNAME.containsIgnoreCase(q))
        ));
    }
}
