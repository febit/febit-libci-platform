/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.ci;

import com.fasterxml.jackson.annotation.JsonProperty;

import org.febit.libci.platform.common.domain.ci.CiVariableKind;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.common.validation.FieldLimits;
import org.febit.libci.platform.common.validation.SecretSize;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

@lombok.Getter
@lombok.Setter
public class CiVariableUpsertForm {

    @NotBlank
    @Size(max = FieldLimits.MAX_CI_VARIABLE_KEY_LENGTH)
    private String key;

    @Schema(accessMode = Schema.AccessMode.WRITE_ONLY)
    @Nullable
    @SecretSize(max = FieldLimits.MAX_CI_VARIABLE_VALUE_LENGTH)
    private SecretString rawValue;

    @Nullable
    @Size(max = FieldLimits.MAX_NAMESPACE_LENGTH)
    private String namespace;

    @Nullable
    private CiVariableKind kind;

    @Nullable
    @JsonProperty("protected")
    private Boolean isProtected;

    @Nullable
    @JsonProperty("masked")
    private Boolean isMasked;

    @Nullable
    @JsonProperty("raw")
    private Boolean isRaw;

    @Nullable
    @JsonProperty("hidden")
    private Boolean isHidden;

    @Nullable
    @Size(max = FieldLimits.MAX_DESC_LENGTH)
    private String description;
}
