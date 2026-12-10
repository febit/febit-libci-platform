/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.credential;

import org.febit.libci.platform.common.domain.auth.RunnerTokenVO;

import org.jspecify.annotations.Nullable;

public interface RunnerTokenIssuer {

    /**
     * A runner must not keep two working tokens.
     */
    RunnerTokenVO rotate(Long runnerId, @Nullable String name, @Nullable RunnerCredentialScope scope);
}
