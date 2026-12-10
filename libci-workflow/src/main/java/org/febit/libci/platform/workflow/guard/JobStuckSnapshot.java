/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.guard;

import org.febit.lang.jackson.JacksonUtils;
import org.springframework.amqp.core.Message;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.workflow.contract.cdc.event.JobStateChangedEvent;
import org.febit.libci.platform.workflow.model.state.JobStateRecord;
import org.febit.libci.platform.workflow.support.MessageBodies;

import org.jspecify.annotations.Nullable;

public record JobStuckSnapshot(
        JobStub job,
        JobAttemptStatus status,
        long revision
) {

    public static JobStuckSnapshot of(JobStateChangedEvent event) {
        var stub = event.job();
        var status = event.state().status();
        var revision = event.revision();
        return new JobStuckSnapshot(stub, status, revision);
    }

    public static JobStuckSnapshot of(JobStateRecord state) {
        return new JobStuckSnapshot(state.key(), state.status(), state.revision());
    }

    @Nullable
    public static JobStuckSnapshot from(Message message) {
        return MessageBodies.decode(message, JobStuckSnapshot.class);
    }

    public String jsonify() {
        return JacksonUtils.jsonify(this);
    }

    public boolean match(@Nullable JobStateRecord state) {
        return state != null
                && state.status() == status
                && state.revision() == revision;
    }

}
