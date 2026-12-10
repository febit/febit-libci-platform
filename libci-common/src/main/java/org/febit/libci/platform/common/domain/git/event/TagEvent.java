/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.git.event;

import jakarta.validation.constraints.NotNull;
import lombok.extern.jackson.Jacksonized;
import org.jspecify.annotations.Nullable;

@Jacksonized
@lombok.Builder(
        builderClassName = "Builder"
)
public record TagEvent(
        EventContext context,
        @NotNull Ref tag,
        @Nullable Commit headCommit
) implements GitEvent {

    @Override
    public String ref() {
        return tag.ref();
    }

    @Nullable
    @Override
    public String commitSha() {
        return tag.sha();
    }
}
