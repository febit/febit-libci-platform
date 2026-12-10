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

import org.febit.libci.platform.common.util.Uuid7;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.jmodel.table.TGitEventLog;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.UUID;
import java.util.function.Consumer;

@lombok.Getter
@lombok.Setter
public class GitEventLogFilter implements SearchForm {

    @Nullable
    @Equals(TGitEventLog.Columns.WEBHOOK_ID)
    @EcmaSafeId
    private Long webhookId;

    @Nullable
    @LessThan(TGitEventLog.Columns.ID)
    private UUID beforeId;

    @Nullable
    @GreaterThan(TGitEventLog.Columns.ID)
    private UUID afterId;

    @Nullable
    private Instant from;

    @Nullable
    private Instant to;

    @Override
    public void apply(DSLContext dsl, Consumer<Condition> consumer) {
        if (from != null) {
            consumer.accept(TGitEventLog.GIT_EVENT_LOG.ID.greaterOrEqual(Uuid7.max(from)));
        }
        if (to != null) {
            var exclusiveMs = to.toEpochMilli();
            if (to.getNano() % 1_000_000 != 0) {
                exclusiveMs += 1;
            }
            consumer.accept(TGitEventLog.GIT_EVENT_LOG.ID.lessThan(Uuid7.min(exclusiveMs)));
        }
    }
}
