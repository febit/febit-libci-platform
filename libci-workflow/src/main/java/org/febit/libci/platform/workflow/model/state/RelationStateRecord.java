/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.model.state;

import org.febit.common.etcd.store.KVRecord;

import org.febit.libci.platform.common.domain.stub.RelationStub;
import org.febit.libci.platform.workflow.contract.state.RelationState;

import org.jspecify.annotations.Nullable;

import java.util.Optional;

public record RelationStateRecord(
        RelationStub key,
        @lombok.With RelationState value,
        long revision
) implements KVRecord<RelationStub, RelationState> {

    public static RelationStateRecord of(RelationStub key, RelationState value, long revision) {
        return new RelationStateRecord(key, value, revision);
    }

    public static RelationStateRecord of(KVRecord<RelationStub, RelationState> src) {
        return of(src.key(), src.value(), src.revision());
    }

    @Nullable
    public static RelationStateRecord of(Optional<KVRecord<RelationStub, RelationState>> src) {
        return src.map(RelationStateRecord::of)
                .orElse(null);
    }
}
