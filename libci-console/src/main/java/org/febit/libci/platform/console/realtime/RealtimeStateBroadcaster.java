/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime;

import org.springframework.stereotype.Component;

import org.febit.libci.platform.console.realtime.model.SubscriptionType;
import org.febit.libci.platform.console.realtime.model.state.IStateEvent;
import org.febit.libci.platform.console.realtime.model.state.JobStateEvent;
import org.febit.libci.platform.console.realtime.model.state.PipelineStateEvent;
import org.febit.libci.platform.console.realtime.model.state.StageStateEvent;
import org.febit.libci.platform.console.realtime.remote.StateNotifier;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class RealtimeStateBroadcaster {

    private final RealtimeSessionManager sessionManager;

    public void broadcast(IStateEvent event) {
        var pipelineId = event.pipelineId();
        var subscribers = sessionManager.findSubscribers(SubscriptionType.PIPELINE_STATE, pipelineId);
        if (subscribers.isEmpty()) {
            log.debug("[Realtime] No subscribers for state event pipelineId={}", pipelineId);
            return;
        }
        var delivered = 0;
        for (var session : subscribers) {
            try {
                var notifier = session.channel().remote(StateNotifier.class);
                switch (event) {
                    case PipelineStateEvent e -> notifier.pipeline(e);
                    case StageStateEvent e -> notifier.stage(e);
                    case JobStateEvent e -> notifier.job(e);
                }
                delivered++;
            } catch (Exception e) {
                log.warn(
                        "[Realtime] Failed to push state event sessionId={}, pipelineId={}",
                        session.sessionId(), pipelineId, e
                );
            }
        }
        log.debug("[Realtime] Pushed state event pipelineId={} delivered={}/{}",
                pipelineId, delivered, subscribers.size());
    }
}
