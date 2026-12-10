/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.model;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.git.GitInstanceKind;
import org.febit.libci.platform.common.domain.git.event.EventActor;
import org.febit.libci.platform.common.domain.git.event.EventContext;
import org.febit.libci.platform.common.domain.git.event.GitEventKind;
import org.febit.libci.platform.common.domain.git.event.PushEvent;
import org.febit.libci.platform.common.domain.git.event.Ref;
import org.febit.libci.platform.common.domain.git.event.Repository;
import org.febit.libci.platform.webhook.WebhookErrors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;

class GitEventOutcomeTest {

    private static final String DELIVERY_ID = "delivery-1";

    private static PushEvent event() {
        var context = EventContext.builder()
                .traceId(EventContext.traceId(DELIVERY_ID, GitEventKind.PUSH))
                .deliveryId(DELIVERY_ID)
                .version(EventContext.V1)
                .provider(GitInstanceKind.GITEA_CE)
                .repository(Repository.builder().id(9101L).fullPath("group/repo").build())
                .sender(EventActor.builder().id(1L).login("alice").build())
                .action(GitEventKind.PUSH)
                .protectedContext(false)
                .build();
        return PushEvent.builder()
                .context(context)
                .branch(new Ref("refs/heads/main", "sha"))
                .build();
    }

    @Test
    void acceptedCarriesOnlyTheEvent() {
        var event = event();

        var accepted = assertInstanceOf(
                GitEventOutcome.Accepted.class, GitEventOutcome.accepted(event));

        assertSame(event, accepted.event());
    }

    @Test
    void disabledCarriesOnlyTheEvent() {
        var event = event();

        var disabled = assertInstanceOf(
                GitEventOutcome.Disabled.class, GitEventOutcome.disabled(event));

        assertSame(event, disabled.event());
    }

    @Test
    void ignoredCarriesOnlyTheDetail() {
        var ignored = assertInstanceOf(
                GitEventOutcome.Ignored.class, GitEventOutcome.ignored("no event: push"));

        assertEquals("no event: push", ignored.detail());
    }

    @Test
    void rejectedCarriesStageErrorAndFormattedDetail() {
        var rejected = assertInstanceOf(GitEventOutcome.Rejected.class, GitEventOutcome.rejected(
                GitEventStage.BIND, WebhookErrors.WEBHOOK_BOUND_MISMATCH,
                "token bound to {0} is not valid for {1}", "group/other", "group/repo"));

        assertEquals(GitEventStage.BIND, rejected.stage());
        assertEquals(WebhookErrors.WEBHOOK_BOUND_MISMATCH, rejected.error());
        assertEquals("token bound to group/other is not valid for group/repo", rejected.detail());
    }
}
