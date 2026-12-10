/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime;

import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.console.realtime.model.state.PipelineStateEvent;
import org.febit.libci.platform.console.repository.PipelineRepo;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class RealtimePipelineStateNotifier {

    private final RealtimeStateBroadcaster broadcaster;
    private final PipelineRepo pipelineRepo;

    public void notifyPersisted(long pipelineId) {
        var po = pipelineRepo.find(PipelineStub.of(pipelineId));
        if (po == null) {
            log.warn("[Realtime] Skip pipeline state notify: pipeline not found pipelineId={}", pipelineId);
            return;
        }
        broadcaster.broadcast(PipelineStateEvent.builder()
                .pipelineId(po.getId())
                .status(po.getStatus())
                .revision(po.getStatusRevision())
                .startedAt(po.getStartedAt())
                .completedAt(po.getCompletedAt())
                .build());
    }
}
