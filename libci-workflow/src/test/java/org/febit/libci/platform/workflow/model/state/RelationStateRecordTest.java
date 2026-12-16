/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.model.state;

import org.junit.jupiter.api.Test;

import org.febit.libci.engine.model.plan.JobRelation;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.domain.stub.RelationStub;
import org.febit.libci.platform.workflow.contract.state.RelationState;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class RelationStateRecordTest {

    private static RelationStub stub() {
        return RelationStub.of(JobStub.of(1L, 1, 1), new JobRelation(1, 2, false, false));
    }

    @Test
    void of_keyValueRevision() {
        var rel = RelationState.undetermined();
        var r = RelationStateRecord.of(stub(), rel, 3L);
        assertEquals(stub(), r.key());
        assertEquals(rel, r.value());
        assertEquals(3L, r.revision());
    }

    @Test
    void of_fromKvRecord() {
        var src = RelationStateRecord.of(stub(), RelationState.undetermined(), 3L);
        assertEquals(src, RelationStateRecord.of(src));
    }

    @Test
    void of_fromOptional_emptyYieldsNull() {
        assertNull(RelationStateRecord.of(Optional.empty()));
    }
}
