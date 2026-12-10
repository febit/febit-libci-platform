/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.model;

import org.febit.boot.validation.EachSize;

import org.febit.libci.platform.common.domain.git.event.GitEvent;
import org.febit.libci.platform.common.domain.git.event.GitEventKind;
import org.febit.libci.platform.common.domain.pipeline.PipelineSource;
import org.febit.libci.platform.common.validation.FieldLimits;
import org.febit.libci.platform.common.validation.GitCommitSha;
import org.febit.libci.platform.common.validation.GitRef;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.Map;

@lombok.Builder(
        builderClassName = "Builder"
)
public record PipelineTriggerParams(
        @Nullable
        @EachSize(max = 1024)
        Map<String, String> variables,
        @NonNull
        @lombok.NonNull
        Long gitRepoId,
        @NonNull
        @lombok.NonNull
        @NotBlank
        @Size(max = 128)
        @GitRef
        String ref,
        @Nullable
        @GitCommitSha(message = "Invalid commit sha")
        String commitSha,
        @Nullable
        @Size(max = FieldLimits.MAX_NAMESPACE_LENGTH)
        String varNamespace,
        @Nullable
        @Size(max = 128)
        String entry,
        @NonNull
        @lombok.NonNull
        PipelineSource source,
        @Nullable Boolean protectedContext,
        @Nullable
        @Size(max = 128)
        String traceId,
        @Nullable
        Boolean traceIdExclusive,
        @Nullable
        @Size(max = 128)
        String deliveryId,
        @Nullable GitEventKind kind,
        @Nullable GitEvent event
) {
}
