/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime.handlers;

import org.febit.common.jsonrpc2.annotation.RpcMapping;
import org.febit.common.jsonrpc2.annotation.RpcRequest;
import org.springframework.stereotype.Component;

@Component
@lombok.RequiredArgsConstructor
@RpcMapping()
public class PingHandler implements RealtimeRpcHandler {

    @RpcRequest("/v1/ping")
    public String ping() {
        return "pong";
    }
}
