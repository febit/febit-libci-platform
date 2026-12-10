/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.model.runner;

import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import org.febit.libci.platform.common.domain.auth.RunnerTokenVO;
import org.febit.libci.platform.common.security.SecretString;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record TokenResetVO(
        @Nullable SecretString token,
        @Nullable Instant tokenExpiresAt
) {

    public static TokenResetVO of(RunnerTokenVO vo) {
        return new TokenResetVO(
                vo.token(),
                vo.tokenExpiresAt()
        );
    }
}
