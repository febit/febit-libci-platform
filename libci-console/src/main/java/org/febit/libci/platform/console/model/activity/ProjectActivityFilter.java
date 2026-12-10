/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.activity;

import org.febit.common.jooq.SearchForm;
import org.febit.common.jooq.annotation.*;
import org.jooq.Condition;
import org.jooq.DSLContext;

import org.febit.libci.platform.common.domain.activity.ProjectActivityObjectType;
import org.febit.libci.platform.common.domain.activity.ProjectActivityType;
import org.febit.libci.platform.common.domain.operation.ActorType;
import org.febit.libci.platform.common.domain.operation.OperationAction;
import org.febit.libci.platform.common.domain.operation.OperationOutcome;
import org.febit.libci.platform.common.domain.operation.OperationSeverity;
import org.febit.libci.platform.common.util.Uuid7;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.jmodel.table.TProjectActivity;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

@lombok.Getter
@lombok.Setter
public class ProjectActivityFilter implements SearchForm {

    @Nullable
    @EcmaSafeId
    @Equals(TProjectActivity.Columns.PROJECT_ID)
    private Long projectId;

    @Nullable
    @In(TProjectActivity.Columns.TYPE)
    private List<ProjectActivityType> types;

    @Nullable
    @In(TProjectActivity.Columns.ACTOR_TYPE)
    private List<ActorType> actorTypes;

    @Nullable
    @In(TProjectActivity.Columns.SEVERITY)
    private List<OperationSeverity> severities;

    @Nullable
    @In(TProjectActivity.Columns.OBJECT_TYPE)
    private List<ProjectActivityObjectType> objectTypes;

    @Nullable
    @In(TProjectActivity.Columns.ACTION)
    private List<OperationAction> actions;

    @Nullable
    @In(TProjectActivity.Columns.OUTCOME)
    private List<OperationOutcome> outcomes;

    @Nullable
    @LessThan(TProjectActivity.Columns.ID)
    private UUID beforeId;

    @Nullable
    @GreaterThan(TProjectActivity.Columns.ID)
    private UUID afterId;

    @Nullable
    private Instant from;

    @Nullable
    private Instant to;

    @Override
    public void apply(DSLContext dsl, Consumer<Condition> consumer) {
        if (from != null) {
            consumer.accept(TProjectActivity.PROJECT_ACTIVITY.ID.greaterOrEqual(Uuid7.max(from)));
        }
        if (to != null) {
            var exclusiveMs = to.toEpochMilli();
            if (to.getNano() % 1_000_000 != 0) {
                exclusiveMs += 1;
            }
            consumer.accept(TProjectActivity.PROJECT_ACTIVITY.ID.lessThan(Uuid7.min(exclusiveMs)));
        }
    }
}
