/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.pipeline;

import org.febit.boot.validation.EachSize;

import org.febit.libci.platform.common.validation.*;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.util.Map;

@lombok.Getter
@lombok.Setter
@lombok.NoArgsConstructor
@lombok.experimental.SuperBuilder
public class PipelineTriggerForm {

    @Nullable
    @EachSize(max = 1024)
    private Map<String, String> variables;

    @NotNull
    @EcmaSafeId
    private Long gitRepoId;

    @NotBlank
    @GitRef
    @Size(max = 128)
    private String ref;

    @Nullable
    @GitCommitSha(message = "Invalid commit sha")
    private String commitSha;

    @Nullable
    @Size(max = FieldLimits.MAX_NAMESPACE_LENGTH)
    private String varNamespace;

    @Nullable
    @Size(max = 128)
    private String entry;
}
