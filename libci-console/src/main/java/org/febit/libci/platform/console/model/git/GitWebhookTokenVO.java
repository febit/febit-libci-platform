/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.git;

import org.febit.libci.platform.common.security.SecretString;

import java.time.Instant;

/**
 * Must never be mixed into the generic config VO: the secret would leak to every list-permitted caller.
 */
@lombok.Getter
@lombok.Setter
public class GitWebhookTokenVO {
    private String url;
    private SecretString token;
    private Instant tokenExpiresAt;
}
