/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.guard;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.model.state.PipelineStateRecord;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class PipelineStuckSnapshotTest {

    private static Message msg(String json) {
        return new Message(json.getBytes(StandardCharsets.UTF_8), new MessageProperties());
    }

    @Test
    void from_emptyBodyYieldsNull() {
        assertNull(PipelineStuckSnapshot.from(msg("")));
    }

    @Test
    void from_malformedJsonYieldsNull() {
        assertNull(PipelineStuckSnapshot.from(msg("{bad")));
    }

    @Test
    void from_validJson_roundTrips() {
        var s = new PipelineStuckSnapshot(PipelineStub.of(1L), PipelineStatus.RUNNING, 7L);
        assertEquals(s, PipelineStuckSnapshot.from(msg(s.jsonify())));
    }

    @TableTest("""
            Scenario                 | recStatus | recRevision | expectMatch
            same status and revision | RUNNING   | 7           | true
            null record              |           |             | false
            status mismatch          | SUCCESS   | 7           | false
            revision mismatch        | RUNNING   | 8           | false
            """)
    void matches(PipelineStatus recStatus, Long recRevision, boolean expectMatch) {
        var snap = new PipelineStuckSnapshot(PipelineStub.of(1L), PipelineStatus.RUNNING, 7L);
        PipelineStateRecord rec = recStatus == null
                ? null
                : new PipelineStateRecord(PipelineStub.of(1L),
                new PipelineState(recStatus, 1, 0, Instant.EPOCH, null, null, null), recRevision);
        assertThat(snap.match(rec))
                .as("recStatus=%s recRevision=%s", recStatus, recRevision)
                .isEqualTo(expectMatch);
    }
}
