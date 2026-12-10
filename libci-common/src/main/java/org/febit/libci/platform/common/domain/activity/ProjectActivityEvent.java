/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.activity;

import org.febit.libci.platform.common.domain.operation.Actor;
import org.febit.libci.platform.common.domain.operation.OperationEvent;

import org.jspecify.annotations.Nullable;

@lombok.Builder(
        builderClassName = "Builder"
)
public record ProjectActivityEvent(
        @lombok.NonNull Long projectId,
        @lombok.NonNull ProjectActivityType eventType,
        @Nullable Actor actor,
        @lombok.NonNull ProjectActivityObjectType objectType,
        @Nullable String objectId,
        @Nullable String objectLabel,
        @lombok.NonNull ProjectActivityData data
) implements OperationEvent {

    public static class Builder {

        public Actor actor() {
            return actor;
        }

        public Builder actor(Actor actor) {
            this.actor = actor;
            return this;
        }
    }
}
