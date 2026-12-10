/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime.rabbit;

import org.springframework.amqp.core.Message;

import org.febit.libci.platform.common.domain.cdc.CdcChange;
import org.febit.libci.platform.console.realtime.model.state.IStateEvent;
import org.febit.libci.platform.console.realtime.model.state.JobStateEvent;
import org.febit.libci.platform.console.realtime.model.state.PipelineStateEvent;
import org.febit.libci.platform.console.realtime.model.state.StageStateEvent;
import org.febit.libci.platform.workflow.contract.cdc.CdcConvert;
import org.febit.libci.platform.workflow.contract.cdc.event.CdcEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.JobHeartbeatLostEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.JobStateChangedEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.JobStateRemovedEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.PipelineStateChangedEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.RunnerHeartbeatLostEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.StageStateChangedEvent;

import lombok.experimental.UtilityClass;
import org.jspecify.annotations.Nullable;

@UtilityClass
public class RealtimeCdcConvert {

    @Nullable
    public IStateEvent toEvent(Message message) {
        return toView(CdcConvert.toEvent(message.getBody()));
    }

    @Nullable
    public IStateEvent toEvent(@Nullable CdcChange change) {
        return toView(CdcConvert.toEvent(change));
    }

    @Nullable
    private static IStateEvent toView(@Nullable CdcEvent event) {
        return switch (event) {
            case PipelineStateChangedEvent e -> PipelineStateEvent.of(e.pipeline(), e.state(), e.revision());
            case StageStateChangedEvent e -> StageStateEvent.of(e.stage(), e.state(), e.revision());
            case JobStateChangedEvent e -> JobStateEvent.of(e.job(), e.state(), e.revision());
            case null -> null;
            case JobHeartbeatLostEvent _, RunnerHeartbeatLostEvent _, JobStateRemovedEvent _ -> null;
        };
    }
}
