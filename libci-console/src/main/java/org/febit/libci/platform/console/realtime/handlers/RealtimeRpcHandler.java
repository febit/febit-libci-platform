/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime.handlers;

import org.febit.libci.platform.console.realtime.RealtimeSession;

public interface RealtimeRpcHandler {

    default RealtimeSession session() {
        return RealtimeSession.requireLocal();
    }
}
