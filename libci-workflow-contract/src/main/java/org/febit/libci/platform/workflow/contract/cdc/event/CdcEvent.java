/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.cdc.event;

public sealed interface CdcEvent permits
        JobHeartbeatLostEvent,
        JobStateChangedEvent,
        JobStateRemovedEvent,
        PipelineStateChangedEvent,
        RunnerHeartbeatLostEvent,
        StageStateChangedEvent {
}
