/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.sse;

import lombok.experimental.UtilityClass;

@UtilityClass
public class TraceSseFrame {

    public static final String EVENT_TRACE = "trace";
    public static final String EVENT_HEARTBEAT = "heartbeat";
    public static final String EVENT_FINISHED = "finished";
    public static final String EVENT_TERMINATED = "terminated";
    public static final String EVENT_SERVER_UNAVAILABLE = "server_unavailable";

    public record FinishedPayload(
            long jobId
    ) {
    }

    public record TerminatedPayload(
            long jobId
    ) {
    }
}
