/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.state;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;

import org.febit.libci.engine.model.plan.JobRelation;
import org.febit.libci.platform.common.domain.job.JobAttemptStatus;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

@lombok.Builder(
        builderClassName = "Builder"
)
@JsonInclude(JsonInclude.Include.NON_NULL)
public record RelationState(
        @lombok.With @Nullable JobAttemptStatus depStatus,
        @lombok.With @Nullable Instant determinedAt,
        @lombok.With @Nullable Instant updatedAt
) implements RelationStateSpec {

    public static RelationState undetermined() {
        return builder()
                .depStatus(null)
                .updatedAt(Instant.now())
                .build();
    }

    public static RelationState determined(JobState state) {
        return builder()
                .depStatus(state.status())
                .determinedAt(state.completedAt())
                .updatedAt(Instant.now())
                .build();
    }

    @JsonIgnore
    public boolean isSatisfied(JobRelation rel) {
        return switch (depStatus) {
            case null -> false;
            case SUCCESS -> true;
            case FAILED, CANCELED, SKIPPED -> rel.optional();
            case CREATED, MANUAL, PENDING, PREPARING, SCHEDULED, DELAYED, RUNNING, CANCELING -> false;
        };
    }
}
