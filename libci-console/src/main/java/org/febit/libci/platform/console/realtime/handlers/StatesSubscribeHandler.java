/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime.handlers;

import org.febit.common.jsonrpc2.annotation.RpcMapping;
import org.febit.common.jsonrpc2.annotation.RpcParamsKind;
import org.febit.common.jsonrpc2.annotation.RpcRequest;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.console.realtime.RealtimeRpcAuthing;
import org.febit.libci.platform.console.realtime.RealtimeSessionManager;
import org.febit.libci.platform.console.realtime.model.SubscriptionType;

import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
@lombok.RequiredArgsConstructor
@RpcMapping("/v1/state/subscribe")
public class StatesSubscribeHandler implements RealtimeRpcHandler {

    private final RealtimeSessionManager sessionManager;
    private final RealtimeRpcAuthing authing;

    @RpcRequest(value = "pipelines", paramsKind = RpcParamsKind.FLATTEN_OBJECT)
    public Map<String, Object> pipelines(List<Long> pipelineIds) {
        var session = session();
        var auth = session.auth();
        if (auth == null) {
            throw RealtimeRpcErrors.REALTIME_UNAUTHORIZED.toException("Unauthorized");
        }

        var ok = new ArrayList<Long>();
        var denied = new ArrayList<Long>();
        for (var pipelineId : pipelineIds) {
            if (session.subscriptionCount() >= RealtimeSessionManager.MAX_SUBSCRIPTIONS_PER_SESSION) {
                denied.add(pipelineId);
                continue;
            }
            if (!authing.canViewPipeline(auth, pipelineId)) {
                denied.add(pipelineId);
                continue;
            }
            var count = sessionManager.subscribe(session.sessionId(), SubscriptionType.PIPELINE_STATE, pipelineId);
            if (count == 0) {
                log.warn(
                        "[Realtime] Subscribe failed, session may be gone sessionId={} pipelineId={}",
                        session.sessionId(), pipelineId
                );
                denied.add(pipelineId);
                continue;
            }
            ok.add(pipelineId);
        }

        log.debug(
                "[Realtime] Subscribed sessionId={}, ok={}, denied={}, deniedIds={}",
                session.sessionId(), ok.size(), denied.size(), denied
        );
        return Map.of("ok", ok, "denied", denied);
    }
}
