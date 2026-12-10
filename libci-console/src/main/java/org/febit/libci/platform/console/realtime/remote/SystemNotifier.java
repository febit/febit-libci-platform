/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime.remote;

import org.febit.common.jsonrpc2.annotation.RpcMapping;
import org.febit.common.jsonrpc2.annotation.RpcNotification;

@RpcMapping("/v1/notification/system")
public interface SystemNotifier extends RealtimeRemoteApi {

    /**
     * Node temporarily unavailable: the client must reconnect gracefully (a new connection load-balances to a live
     * node).
     */
    @RpcNotification("unavailable")
    void unavailable();
}
