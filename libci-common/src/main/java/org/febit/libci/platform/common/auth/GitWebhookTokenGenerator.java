/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.auth;

import org.febit.libci.platform.common.domain.auth.GitWebhookToken;

/**
 * A token is scoped to one webhook row and must never be reused across rows.
 */
public interface GitWebhookTokenGenerator {

    GitWebhookToken forWebhook(Long repoId, Long webhookId, int webhookVersion, Long credentialId);
}
