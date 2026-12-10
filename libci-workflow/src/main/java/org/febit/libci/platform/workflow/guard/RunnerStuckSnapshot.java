/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.guard;

import org.febit.lang.jackson.JacksonUtils;
import org.springframework.amqp.core.Message;

import org.febit.libci.platform.common.domain.stub.RunnerStub;
import org.febit.libci.platform.workflow.support.MessageBodies;

import org.jspecify.annotations.Nullable;

public record RunnerStuckSnapshot(
        long runnerId
) {

    public static RunnerStuckSnapshot of(RunnerStub runner) {
        return new RunnerStuckSnapshot(runner.id());
    }

    @Nullable
    public static RunnerStuckSnapshot from(Message message) {
        return MessageBodies.decode(message, RunnerStuckSnapshot.class);
    }

    public RunnerStub runner() {
        return RunnerStub.of(runnerId);
    }

    public String jsonify() {
        return JacksonUtils.jsonify(this);
    }
}
