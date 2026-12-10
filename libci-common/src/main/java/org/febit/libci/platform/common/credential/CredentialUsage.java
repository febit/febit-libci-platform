/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.credential;

/**
 * @param lastUsedMs   epoch millis of the last use, 0 when never used
 * @param hitsLastHour hits in the current hour bucket, not a rolling 60 minute window
 */
public record CredentialUsage(long lastUsedMs, long hitsLastHour) {
}
