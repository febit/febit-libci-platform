/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.console.realtime.model.SubscriptionType;
import org.febit.libci.platform.console.repository.PipelineRepo;
import org.febit.libci.platform.jmodel.po.PipelinePO;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RealtimePipelineStateNotifierTest {

    private final RealtimeSessionManager manager = FakeWebSocketSession.newManager();
    private final RealtimeStateBroadcaster broadcaster = new RealtimeStateBroadcaster(manager);
    private final PipelineRepo repo = mock(PipelineRepo.class);
    private final RealtimePipelineStateNotifier notifier = new RealtimePipelineStateNotifier(broadcaster, repo);

    private FakeWebSocketSession subscribe(long pipelineId) {
        var ws = new FakeWebSocketSession("s1");
        manager.register(ws);
        manager.subscribe("s1", SubscriptionType.PIPELINE_STATE, pipelineId);
        return ws;
    }

    @Test
    void notifyPersistedPushesPersistedStatusToSubscribers() {
        var ws = subscribe(1L);
        var po = new PipelinePO();
        po.setId(1L);
        po.setStatus(PipelineStatus.CANCELED);
        po.setStatusRevision(Long.MAX_VALUE);
        po.setStartedAt(Instant.parse("2026-08-30T07:12:45Z"));
        po.setCompletedAt(Instant.parse("2026-08-30T07:12:45Z"));
        when(repo.find(PipelineStub.of(1L))).thenReturn(po);

        notifier.notifyPersisted(1L);

        assertThat(ws.sentMessages())
                .anyMatch(s -> s.contains("/v1/notification/states/pipeline") && s.contains("canceled"));
    }

    @Test
    void notifyPersistedSkipsMissingPipeline() {
        var ws = subscribe(1L);
        when(repo.find(PipelineStub.of(1L))).thenReturn(null);

        notifier.notifyPersisted(1L);

        assertThat(ws.sentMessages()).isEmpty();
    }
}
