/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.guard;

import org.febit.lang.jackson.JacksonUtils;
import org.springframework.amqp.core.Message;

import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.workflow.contract.cdc.event.PipelineStateChangedEvent;
import org.febit.libci.platform.workflow.model.state.PipelineStateRecord;
import org.febit.libci.platform.workflow.support.MessageBodies;

import org.jspecify.annotations.Nullable;

public record PipelineStuckSnapshot(
        PipelineStub pipeline,
        PipelineStatus status,
        long revision
) {

    public static PipelineStuckSnapshot of(PipelineStateChangedEvent event) {
        var stub = event.pipeline();
        var status = event.state().status();
        var revision = event.revision();
        return new PipelineStuckSnapshot(stub, status, revision);
    }

    @Nullable
    public static PipelineStuckSnapshot from(Message message) {
        return MessageBodies.decode(message, PipelineStuckSnapshot.class);
    }

    public String jsonify() {
        return JacksonUtils.jsonify(this);
    }

    public boolean match(@Nullable PipelineStateRecord pipe) {
        return pipe != null
                && pipe.status() == status
                && pipe.revision() == revision;
    }

}
