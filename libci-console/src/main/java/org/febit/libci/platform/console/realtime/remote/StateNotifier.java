/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime.remote;

import org.febit.common.jsonrpc2.annotation.RpcMapping;
import org.febit.common.jsonrpc2.annotation.RpcNotification;

import org.febit.libci.platform.console.realtime.model.state.JobStateEvent;
import org.febit.libci.platform.console.realtime.model.state.PipelineStateEvent;
import org.febit.libci.platform.console.realtime.model.state.StageStateEvent;

@RpcMapping("/v1/notification/states")
public interface StateNotifier extends RealtimeRemoteApi {

    @RpcNotification("pipeline")
    void pipeline(PipelineStateEvent event);

    @RpcNotification("stage")
    void stage(StageStateEvent event);

    @RpcNotification("job")
    void job(JobStateEvent event);
}
