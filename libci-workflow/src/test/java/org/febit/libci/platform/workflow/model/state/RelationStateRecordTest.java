/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.model.state;

import org.junit.jupiter.api.Test;

import org.febit.libci.engine.model.plan.JobRelation;
import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.job.RunWhen;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.domain.stub.RelationStub;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.RelationState;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RelationStateRecordTest {

    private static RelationStub stub() {
        return RelationStub.of(JobStub.of(1L, 1, 1), new JobRelation(1, 2, false, false));
    }

    @Test
    void of_keyValueVersion() {
        var rel = RelationState.undetermined();
        var r = RelationStateRecord.of(stub(), rel, 3L);
        assertEquals(stub(), r.key());
        assertEquals(rel, r.value());
        assertEquals(3L, r.version());
    }

    @Test
    void withValueAndWithVersion_preserveOtherFields() {
        var src = RelationStateRecord.of(stub(), RelationState.undetermined(), 3L);
        var next = RelationState.determined(
                JobState.builder()
                        .jobId(1L).stageIid(1).jobIid(1).attempt(1)
                        .status(JobAttemptStatus.SUCCESS)
                        .retryMax(0)
                        .dependencies(List.of()).dependents(List.of())
                        .when(RunWhen.ON_SUCCESS)
                        .initiatedAt(Instant.EPOCH).build());
        assertEquals(new RelationStateRecord(stub(), next, 3L), src.withValue(next));
        assertEquals(new RelationStateRecord(stub(), src.value(), 8L), src.withVersion(8L));
    }
}
