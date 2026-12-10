/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.git;

import org.febit.libci.platform.common.domain.ci.ProtectedRef;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;

import java.util.List;

@lombok.Getter
@lombok.Setter
public class GitWebhookPreviewForm {

    @Nullable
    @Valid
    private List<ProtectedRef> refsInclude;

    @Nullable
    @Valid
    private List<ProtectedRef> refsExclude;

    @NotNull
    private String ref;
}
