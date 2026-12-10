/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.audit;

import org.febit.common.jooq.SearchForm;
import org.febit.common.jooq.annotation.*;
import org.jooq.Condition;
import org.jooq.DSLContext;

import org.febit.libci.platform.common.domain.audit.SysAuditObjectType;
import org.febit.libci.platform.common.domain.audit.SysAuditType;
import org.febit.libci.platform.common.domain.operation.ActorType;
import org.febit.libci.platform.common.domain.operation.OperationAction;
import org.febit.libci.platform.common.domain.operation.OperationOutcome;
import org.febit.libci.platform.common.domain.operation.OperationSeverity;
import org.febit.libci.platform.common.util.Uuid7;
import org.febit.libci.platform.jmodel.table.TSysAudit;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

@lombok.Getter
@lombok.Setter
public class SysAuditFilter implements SearchForm {

    @Nullable
    @In(TSysAudit.Columns.TYPE)
    private List<SysAuditType> types;

    @Nullable
    @In(TSysAudit.Columns.ACTOR_TYPE)
    private List<ActorType> actorTypes;

    @Nullable
    @In(TSysAudit.Columns.SEVERITY)
    private List<OperationSeverity> severities;

    @Nullable
    @In(TSysAudit.Columns.OBJECT_TYPE)
    private List<SysAuditObjectType> objectTypes;

    @Nullable
    @In(TSysAudit.Columns.ACTION)
    private List<OperationAction> actions;

    @Nullable
    @In(TSysAudit.Columns.OUTCOME)
    private List<OperationOutcome> outcomes;

    @Schema(description = "Exact match only, e.g. project:123")
    @Nullable
    @Size(max = 255)
    @Equals(TSysAudit.Columns.OBJECT_ID)
    private String objectId;

    @Nullable
    @LessThan(TSysAudit.Columns.ID)
    private UUID beforeId;

    @Nullable
    @GreaterThan(TSysAudit.Columns.ID)
    private UUID afterId;

    @Nullable
    private Instant from;

    @Nullable
    private Instant to;

    @Override
    public void apply(DSLContext dsl, Consumer<Condition> consumer) {
        if (from != null) {
            consumer.accept(TSysAudit.SYS_AUDIT.ID.greaterOrEqual(Uuid7.max(from)));
        }
        if (to != null) {
            var exclusiveMs = to.toEpochMilli();
            if (to.getNano() % 1_000_000 != 0) {
                exclusiveMs += 1;
            }
            consumer.accept(TSysAudit.SYS_AUDIT.ID.lessThan(Uuid7.min(exclusiveMs)));
        }
    }
}
