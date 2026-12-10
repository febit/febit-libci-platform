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

import org.febit.libci.platform.console.realtime.RealtimeSessionManager;
import org.febit.libci.platform.console.realtime.model.SubscriptionType;

import lombok.extern.slf4j.Slf4j;

import java.util.List;

@Slf4j
@Component
@lombok.RequiredArgsConstructor
@RpcMapping("/v1/state/unsubscribe")
public class StatesUnsubscribeHandler implements RealtimeRpcHandler {

    private final RealtimeSessionManager sessionManager;

    @RpcRequest(value = "pipelines", paramsKind = RpcParamsKind.FLATTEN_OBJECT)
    public void pipelines(List<Long> pipelineIds) {
        var session = session();
        if (session.auth() == null) {
            throw RealtimeRpcErrors.REALTIME_UNAUTHORIZED.toException("Unauthorized");
        }
        for (var pipelineId : pipelineIds) {
            sessionManager.unsubscribe(session.sessionId(), SubscriptionType.PIPELINE_STATE, pipelineId);
        }
        log.debug(
                "[Realtime] Unsubscribed sessionId={}, requested={}, pipelines={}",
                session.sessionId(), pipelineIds.size(), pipelineIds
        );
    }
}
