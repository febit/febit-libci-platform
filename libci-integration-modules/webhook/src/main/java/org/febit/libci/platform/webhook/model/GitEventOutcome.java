/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.model;

import org.febit.libci.platform.common.domain.git.event.GitEvent;
import org.febit.libci.platform.webhook.WebhookErrors;

import java.text.MessageFormat;

public sealed interface GitEventOutcome
        permits GitEventOutcome.Accepted,
        GitEventOutcome.Disabled,
        GitEventOutcome.Ignored,
        GitEventOutcome.Rejected {

    static Accepted accepted(GitEvent event) {
        return new Accepted(event);
    }

    static Disabled disabled(GitEvent event) {
        return new Disabled(event);
    }

    static Ignored ignored(String detail) {
        return new Ignored(detail);
    }

    static Rejected rejected(GitEventStage stage, WebhookErrors error, String pattern, Object... args) {
        return new Rejected(stage, error, MessageFormat.format(pattern, args));
    }

    static Rejected payloadTooLarge() {
        return rejected(
                GitEventStage.PARSE, WebhookErrors.WEBHOOK_PAYLOAD_TOO_LARGE, "payload too large");
    }

    static Rejected invalidPayloadJson(String eventType) {
        return rejected(
                GitEventStage.PARSE, WebhookErrors.WEBHOOK_PAYLOAD_INVALID,
                "invalid payload json: {0}", eventType);
    }

    record Accepted(GitEvent event) implements GitEventOutcome {
    }

    record Disabled(GitEvent event) implements GitEventOutcome {
    }

    record Ignored(String detail) implements GitEventOutcome {
    }

    record Rejected(GitEventStage stage, WebhookErrors error, String detail) implements GitEventOutcome {
    }
}
