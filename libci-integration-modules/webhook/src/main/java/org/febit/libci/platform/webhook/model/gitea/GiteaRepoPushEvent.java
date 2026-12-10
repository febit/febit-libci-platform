/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.model.gitea;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import org.febit.libci.platform.common.domain.git.event.GitEventKind;
import org.febit.libci.platform.common.git.GitRefs;
import org.febit.libci.platform.common.git.GitShas;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.extern.jackson.Jacksonized;
import org.jspecify.annotations.Nullable;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
@Jacksonized
@lombok.Builder(
        builderClassName = "Builder"
)
public record GiteaRepoPushEvent(
        @Valid @NotNull GiteaRepository repository,
        @Valid @NotNull GiteaUser sender,
        @Valid @Nullable GiteaUser pusher,
        @NotBlank @Size(max = 1024) String ref,
        @NotBlank String before,
        @NotBlank String after,
        @Nullable Boolean forced,
        @NotBlank String compareUrl,
        @NotNull Integer totalCommits,
        @NotNull List<@Valid GiteaCommit> commits,
        @Valid @Nullable GiteaCommit headCommit
) implements GiteaEvent {

    @Override
    public GiteaEventKind eventKind() {
        return GiteaEventKind.PUSH;
    }

    public GitEventKind toEventKind() {
        if (!GitRefs.isTagRef(ref)) {
            return GitEventKind.PUSH;
        }
        return GitShas.isZero(after) ? GitEventKind.TAG_REMOVED : GitEventKind.TAG_CREATED;
    }
}
