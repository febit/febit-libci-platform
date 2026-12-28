/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.model.state;

import org.febit.libci.platform.common.domain.stub.RelationStub;
import org.febit.libci.platform.workflow.contract.state.RelationState;
import org.febit.libci.platform.workflow.contract.state.RelationStateCell;

public record RelationStateRecord(
        RelationStub key,
        RelationState value,
        long version
) implements RelationStateCell<RelationState> {

    public static RelationStateRecord of(RelationStub key, RelationState value, long version) {
        return new RelationStateRecord(key, value, version);
    }

    @Override
    public RelationStateCell<RelationState> withValue(RelationState next) {
        return new RelationStateRecord(key, next, version);
    }

    @Override
    public RelationStateCell<RelationState> withVersion(long version) {
        return new RelationStateRecord(key, value, version);
    }
}
