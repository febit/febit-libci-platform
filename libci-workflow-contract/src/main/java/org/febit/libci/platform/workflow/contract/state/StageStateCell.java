/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.state;

import org.febit.libci.platform.common.domain.stage.StageStatus;
import org.febit.libci.platform.common.domain.stub.StageStub;

public interface StageStateCell<S extends StageStateSpec> extends StateCell<StageStub, S> {

    @Override
    StageStateCell<S> withValue(S value);

    @Override
    StageStateCell<S> withVersion(long version);

    default StageStatus status() {
        return value().status();
    }

    default boolean isTerminal() {
        return status().isTerminal();
    }
}
