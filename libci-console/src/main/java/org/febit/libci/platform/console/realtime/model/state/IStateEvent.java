/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime.model.state;

public sealed interface IStateEvent
        permits JobStateEvent, PipelineStateEvent, StageStateEvent {

    Long pipelineId();
}
