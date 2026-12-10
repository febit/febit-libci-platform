/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.credential;

import java.util.Collection;
import java.util.Map;

/**
 * Credentials with no recorded usage are absent from the result rather than mapped to a sentinel.
 */
public interface IssuedCredentialUsageReader {

    IssuedCredentialUsageReader NOOP = credentialIds -> Map.of();

    Map<Long, CredentialUsage> read(Collection<Long> credentialIds);
}
