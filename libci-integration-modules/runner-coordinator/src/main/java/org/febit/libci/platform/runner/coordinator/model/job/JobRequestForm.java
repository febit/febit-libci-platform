/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.model.job;

import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import org.febit.libci.platform.common.domain.runner.RunnerInfo;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.common.validation.FieldLimits;
import org.febit.libci.platform.common.validation.SecretSize;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import org.jspecify.annotations.Nullable;

@lombok.Builder(
        builderClassName = "Builder"
)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record JobRequestForm(
        @Schema(accessMode = Schema.AccessMode.WRITE_ONLY)
        @SecretSize(max = FieldLimits.MAX_AUTH_TOKEN_LENGTH)
        @Nullable SecretString token,
        @Nullable String systemId,
        @Nullable String lastUpdate,
        @Nullable
        @Valid
        RunnerInfo info,
        @Nullable Session session
) {

    @lombok.Builder(
            builderClassName = "Builder"
    )
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record Session(
            @Nullable String url,
            @Nullable String certificate,
            @Nullable String authorization
    ) {
    }

}
