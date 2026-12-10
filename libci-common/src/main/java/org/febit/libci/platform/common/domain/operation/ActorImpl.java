/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.operation;

import org.febit.libci.platform.common.domain.auth.SubjectIds;

import lombok.With;
import lombok.extern.jackson.Jacksonized;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

@Jacksonized
@lombok.Builder(
        builderClassName = "Builder"
)
public record ActorImpl(
        ActorType type,
        @Nullable String identifier,
        @With @Nullable String sourceIp
) implements Actor {

    public ActorImpl {
        Objects.requireNonNull(type, "type");
        identifier = SubjectIds.truncate(identifier);
    }

    public static ActorImpl copyOf(Actor actor) {
        return new ActorImpl(actor.type(), actor.identifier(), actor.sourceIp());
    }
}
