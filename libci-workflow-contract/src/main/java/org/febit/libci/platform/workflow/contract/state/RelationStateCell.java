/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.state;

import org.febit.libci.engine.model.plan.JobRelation;
import org.febit.libci.platform.common.domain.stub.RelationStub;

public interface RelationStateCell<R extends RelationStateSpec> extends StateCell<RelationStub, R> {

    @Override
    RelationStateCell<R> withValue(R value);

    @Override
    RelationStateCell<R> withVersion(long version);

    default boolean isSatisfied(JobRelation rel) {
        var depStatus = value().depStatus();
        if (depStatus == null) {
            return false;
        }
        return switch (depStatus) {
            case SUCCESS -> true;
            case FAILED, CANCELED, SKIPPED -> rel.optional();
            case CREATED, MANUAL, PENDING, PREPARING, SCHEDULED, DELAYED, RUNNING, CANCELING -> false;
        };
    }
}
