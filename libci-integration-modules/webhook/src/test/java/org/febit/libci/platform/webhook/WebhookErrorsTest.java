/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook;

import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.common.domain.git.event.GitEventDecision;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WebhookErrorsTest {

    @TableTest("""
        Scenario          | error                     | eventDecision
        invalid payload   | WEBHOOK_PAYLOAD_INVALID   | INVALID
        payload too large | WEBHOOK_PAYLOAD_TOO_LARGE | INVALID
        bound mismatch    | WEBHOOK_BOUND_MISMATCH    | BOUND_MISMATCH
        token stale       | WEBHOOK_TOKEN_STALE       | TOKEN_STALE
        """)
    void rejectionCarriesItsEventDecision(WebhookErrors error, GitEventDecision eventDecision) {
        assertEquals(eventDecision, error.getDecision());
    }

    /**
     * The rejection counter exists only for failure statuses: a rejection mapped to a success status would be counted as
     * finished but never alerted on.
     */
    @Test
    void everyRejectionStatusIsAFailure() {
        for (var error : WebhookErrors.values()) {
            assertTrue(error.getDecision().failure(), error.name());
        }
    }
}
