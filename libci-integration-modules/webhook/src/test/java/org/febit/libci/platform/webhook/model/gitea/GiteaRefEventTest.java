/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.model.gitea;

import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GiteaRefEventTest {

    private static GiteaRepoDeleteEvent deleteEvent(String refType) {
        return GiteaRepoDeleteEvent.builder()
                .ref("v1.0")
                .refType(refType)
                .pusherType("user")
                .build();
    }

    private static GiteaRepoCreateEvent createEvent(String refType) {
        return GiteaRepoCreateEvent.builder()
                .ref("v1.0")
                .refType(refType)
                .sha("sha")
                .build();
    }

    @TableTest("""
        Scenario      | refType    | isTag | isBranch
        tag           | tag        | true  | false
        tag upper     | TAG        | true  | false
        padded branch | " branch " | false | true
        branch        | branch     | false | true
        other type    | wiki       | false | false
        """)
    void classifiesTheRefType(String refType, boolean isTag, boolean isBranch) {
        var event = deleteEvent(refType);

        assertTrue(isTag == event.isTagRef(), "isTagRef of %s".formatted(refType));
        assertTrue(isBranch == event.isBranchRef(), "isBranchRef of %s".formatted(refType));
    }

    @Test
    void createEventOnlyKnowsTags() {
        assertTrue(createEvent("tag").isTagRef());
        assertFalse(createEvent("branch").isTagRef());
    }
}
