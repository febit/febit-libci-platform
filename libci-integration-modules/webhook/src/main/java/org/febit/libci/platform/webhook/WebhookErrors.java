/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook;

import org.febit.boot.util.IErrors;

import org.febit.libci.platform.common.domain.git.event.GitEventDecision;

/**
 * Codes must keep the {@code WEBHOOK_*} prefix: the flat code space is shared with {@code CONSOLE_*} / {@code GITEA_*}.
 */
@lombok.Getter
@lombok.RequiredArgsConstructor
public enum WebhookErrors implements IErrors {

    WEBHOOK_PAYLOAD_INVALID(422, Logger.WARN, GitEventDecision.INVALID),
    WEBHOOK_PAYLOAD_TOO_LARGE(413, Logger.WARN, GitEventDecision.INVALID),
    WEBHOOK_BOUND_MISMATCH(403, Logger.WARN, GitEventDecision.BOUND_MISMATCH),
    WEBHOOK_TOKEN_STALE(401, Logger.WARN, GitEventDecision.TOKEN_STALE),
    ;

    private final int status;
    private final Logger logger;
    private final GitEventDecision decision;
}
