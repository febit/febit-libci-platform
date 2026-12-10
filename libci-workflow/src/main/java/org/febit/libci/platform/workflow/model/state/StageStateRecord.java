/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.model.state;

import org.febit.common.etcd.store.KVRecord;

import org.febit.libci.platform.common.domain.stage.StageStatus;
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.workflow.contract.state.StageState;

import org.jspecify.annotations.Nullable;

import java.util.Optional;

public record StageStateRecord(
        StageStub key,
        @lombok.With StageState value,
        long revision
) implements KVRecord<StageStub, StageState> {

    public static StageStateRecord of(KVRecord<StageStub, StageState> kv) {
        return new StageStateRecord(kv.key(), kv.value(), kv.revision());
    }

    @Nullable
    public static StageStateRecord of(Optional<KVRecord<StageStub, StageState>> kv) {
        return kv.map(StageStateRecord::of)
                .orElse(null);
    }

    public StageStatus status() {
        return value.status();
    }

    public boolean isTerminal() {
        return value.isTerminal();
    }
}
