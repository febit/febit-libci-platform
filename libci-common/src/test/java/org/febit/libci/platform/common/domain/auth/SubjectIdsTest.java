/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.auth;

import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class SubjectIdsTest {

    @TableTest("""
            Scenario   | kind       | code    | expect
            user       | USER       | 7       | user:7
            bot        | BOT        | 8       | bot:8
            runner     | RUNNER     | 3       | runner:3
            runner job | RUNNER_JOB | 9       | runner:9
            internal    | INTERNAL    | 0       | internal:0
            git webhook | GIT_WEBHOOK | octocat | git_webhook:octocat
            external   | EXTERNAL   | octocat | external:octocat
            """)
    void buildsIdentityFromKindAndCode(SubjectKind kind, String code, String expect) {
        assertEquals(expect, SubjectIds.of(kind, code));
    }

    @Test
    void truncatesOverlongIdentity() {
        var raw = SubjectIds.of(SubjectKind.GIT_WEBHOOK, "x".repeat(SubjectIds.MAX_LENGTH));

        assertEquals(SubjectIds.MAX_LENGTH, raw.length());
    }

    @Test
    void parsesOnFirstColon() {
        var parsed = SubjectIds.parse("git_webhook:group/sub:name");

        assertNotNull(parsed);
        assertEquals("git_webhook", parsed.scope());
        assertEquals("group/sub:name", parsed.code());
    }

    @Test
    void parseRejectsBareAndMalformedValues() {
        assertNull(SubjectIds.parse("system"));
        assertNull(SubjectIds.parse("anonymous"));
        assertNull(SubjectIds.parse("alice"));
        assertNull(SubjectIds.parse(""));
        assertNull(SubjectIds.parse(null));
        assertNull(SubjectIds.parse(":x"));
        assertNull(SubjectIds.parse("x:"));
    }
}
