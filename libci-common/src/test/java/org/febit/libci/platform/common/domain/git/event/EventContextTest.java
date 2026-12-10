/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.git.event;

import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.common.domain.git.GitInstanceKind;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class EventContextTest {

    @Test
    void eventId_isStableForSameDeliveryAndAction() {
        var first = EventContext.traceId("delivery-1", GitEventKind.PUSH);
        var second = EventContext.traceId("delivery-1", GitEventKind.PUSH);

        assertEquals(first, second);
    }

    @Test
    void eventId_differsByActionForSameDelivery() {
        var push = EventContext.traceId("delivery-1", GitEventKind.PUSH);
        var tag = EventContext.traceId("delivery-1", GitEventKind.TAG_CREATED);

        assertNotEquals(push, tag);
    }

    @Test
    void eventId_isRandomWhenDeliveryMissing() {
        var first = EventContext.traceId(null, GitEventKind.PUSH);
        var second = EventContext.traceId(null, GitEventKind.PUSH);

        assertNotNull(first);
        assertNotEquals(first, second);
    }

    @Test
    void deliveryId_isRawFactAndTraceIdDerived() {
        var deliveryId = "gitlab-event-uuid";
        var action = GitEventKind.PUSH;
        var context = EventContext.builder()
                .traceId(EventContext.traceId(deliveryId, action))
                .deliveryId(deliveryId)
                .version(EventContext.V1)
                .provider(GitInstanceKind.GITEA_CE)
                .repository(Repository.builder().id(1L).fullPath("group/repo").build())
                .sender(EventActor.builder().id(1L).login("alice").build())
                .action(action)
                .protectedContext(false)
                .build();

        assertEquals(deliveryId, context.deliveryId());
        assertEquals(EventContext.traceId(deliveryId, action), context.traceId());
    }

    @TableTest("""
            Scenario                | action                | repoProtected | expectProtected
            push follows repo       | PUSH                  | true          | true
            push unprotected repo   | PUSH                  | false         | false
            tag created follows repo | TAG_CREATED          | true          | true
            tag removed follows repo | TAG_REMOVED          | true          | true
            mr opened is not protected | MERGE_REQUEST_OPENED | true        | false
            mr updated is not protected | MERGE_REQUEST_UPDATED | true      | false
            mr merged is not protected | MERGE_REQUEST_MERGED | true        | false
            command is not protected | COMMAND              | true          | false
            """)
    void protectedContextOf(GitEventKind action, boolean repoProtected, boolean expectProtected) {
        assertThat(EventContext.protectedContextOf(action, repoProtected))
                .as("action=%s repoProtected=%s", action, repoProtected)
                .isEqualTo(expectProtected);
    }
}
