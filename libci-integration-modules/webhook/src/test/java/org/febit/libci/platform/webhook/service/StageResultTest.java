/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.service;
import org.junit.jupiter.api.Test;

import org.febit.libci.platform.webhook.model.GitEventOutcome;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;

class StageResultTest {

    private static GitEventOutcome outcome() {
        return GitEventOutcome.ignored("unsupported or ping event: ping");
    }

    @Test
    void passCarriesTheProductOnly() {
        var result = GiteaWebhookEventBuilder.StageResult.pass("payload");

        var pass = assertInstanceOf(GiteaWebhookEventBuilder.StageResult.Pass.class, result);
        assertEquals("payload", pass.product());
    }

    @Test
    void endCarriesTheOutcomeOnly() {
        var outcome = outcome();
        var result = GiteaWebhookEventBuilder.StageResult.end(outcome);

        var end = assertInstanceOf(GiteaWebhookEventBuilder.StageResult.End.class, result);
        assertSame(outcome, end.outcome());
    }
}
