/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.ci;

import com.fasterxml.jackson.annotation.JsonProperty;

import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.validation.FieldLimits;
import org.febit.libci.platform.common.validation.NamespaceName;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

@lombok.Getter
@lombok.Setter
public class CiVarNamespaceForm {

    @NotNull
    @EcmaSafeId
    private Long projectId;

    @NotNull
    @NamespaceName
    @Size(max = FieldLimits.MAX_NAMESPACE_LENGTH)
    private String name;

    @Size(max = 32)
    private String tier = "other";

    @JsonProperty("protected")
    private Boolean isProtected = Boolean.FALSE;

    private Boolean requireApproval = Boolean.FALSE;

    @Nullable
    private Instant autoStopAt;

    @Size(max = FieldLimits.MAX_DESC_LENGTH)
    private String description = "";
}
