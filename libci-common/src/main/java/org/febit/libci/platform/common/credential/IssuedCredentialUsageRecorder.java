/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.credential;

import org.jspecify.annotations.Nullable;

/**
 * Implementations must be non-blocking and never throw: usage statistics are a side channel and must not affect
 * authentication.
 */
public interface IssuedCredentialUsageRecorder {

    void record(@Nullable Long credentialId);
}
