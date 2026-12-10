/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.git;

import org.febit.libci.platform.common.domain.ci.ProtectedRef;
import org.febit.libci.platform.common.domain.git.event.GitEventKind;
import org.febit.libci.platform.common.validation.FieldLimits;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.util.List;

@Schema(description = "Omitted fields take defaults (all events, no filter); an empty array means none")
@lombok.Getter
@lombok.Setter
public class GitWebhookCreateForm {

    // Wrapper type + @NotNull: "not passed" and "explicit false" must stay distinguishable.
    @NotNull
    private Boolean enabled;

    @Nullable
    @Size(max = FieldLimits.MAX_WEBHOOK_NAME_LENGTH)
    private String name;

    @Nullable
    @Valid
    private List<GitEventKind> events;

    @Nullable
    @Valid
    private List<ProtectedRef> refsInclude;

    @Nullable
    @Valid
    private List<ProtectedRef> refsExclude;
}
