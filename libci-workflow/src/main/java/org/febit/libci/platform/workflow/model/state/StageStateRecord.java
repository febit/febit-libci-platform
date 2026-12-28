/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.model.state;

import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.contract.state.StageStateCell;

public record StageStateRecord(
        StageStub key,
        StageState value,
        long version
) implements StageStateCell<StageState> {

    public static StageStateRecord of(StageStub key, StageState value, long version) {
        return new StageStateRecord(key, value, version);
    }

    @Override
    public StageStateCell<StageState> withValue(StageState next) {
        return new StageStateRecord(key, next, version);
    }

    @Override
    public StageStateCell<StageState> withVersion(long version) {
        return new StageStateRecord(key, value, version);
    }
}
