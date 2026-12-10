/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.console.realtime.model.SubscriptionType;
import org.febit.libci.platform.console.realtime.model.state.PipelineStateEvent;

import static org.assertj.core.api.Assertions.assertThat;

class RealtimeStateBroadcasterTest {

    private final RealtimeSessionManager manager = FakeWebSocketSession.newManager();
    private final RealtimeStateBroadcaster broadcaster = new RealtimeStateBroadcaster(manager);

    private FakeWebSocketSession subscribe(long pipelineId) {
        var ws = new FakeWebSocketSession("s1");
        manager.register(ws);
        manager.subscribe("s1", SubscriptionType.PIPELINE_STATE, pipelineId);
        return ws;
    }

    @Test
    void broadcastPushesPipelineEventToSubscribers() {
        var ws = subscribe(1L);

        broadcaster.broadcast(PipelineStateEvent.builder()
                .pipelineId(1L)
                .status(PipelineStatus.CANCELED)
                .revision(Long.MAX_VALUE)
                .build());

        assertThat(ws.sentMessages())
                .anyMatch(s -> s.contains("/v1/notification/states/pipeline") && s.contains("canceled"));
    }

    @Test
    void broadcastWithoutSubscribersIsNoOp() {
        var ws = new FakeWebSocketSession("s1");
        manager.register(ws);

        broadcaster.broadcast(PipelineStateEvent.builder()
                .pipelineId(1L)
                .status(PipelineStatus.CANCELED)
                .revision(Long.MAX_VALUE)
                .build());

        assertThat(ws.sentMessages()).isEmpty();
    }
}
