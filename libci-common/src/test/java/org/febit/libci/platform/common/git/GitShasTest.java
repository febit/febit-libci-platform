/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.git;

import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class GitShasTest {

    private static final String SHA1 = "0123456789abcdef0123456789abcdef01234567";
    private static final String SHA256 = SHA1 + SHA1.substring(0, 24);

    @Test
    void shortSha_defaultsToRepoScreenLength() {
        assertEquals("0123456789", GitShas.shortSha(SHA1));
    }

    @TableTest("""
            Scenario       | sha      | length | expect
            longer cut     | 0123456789abcdef | 10     | 0123456789
            ci short cut   | 0123456789abcdef | 8      | 01234567
            exact as is    | 0123456789       | 10     | 0123456789
            shorter as is  | abc              | 10     | abc
            """)
    void shortSha(String sha, int length, String expect) {
        assertThat(GitShas.shortSha(sha, length))
                .as("sha=%s length=%d", sha, length)
                .isEqualTo(expect);
    }

    @Test
    void isZero_matchesOnlyAllZeroObjectId() {
        assertTrue(GitShas.isZero(GitShas.ZERO));
        assertFalse(GitShas.isZero(SHA1));
        assertFalse(GitShas.isZero(null));
    }

    @Test
    void isCommitId_acceptsSha1AndSha256() {
        assertTrue(GitShas.isCommitId(SHA1));
        assertTrue(GitShas.isCommitId(SHA256));
    }

    @TableTest("""
            Scenario          | sha                                        | expectCommitId
            too short         | 0123456789abcdef0123456789abcdef0123456   | false
            too long          | 0123456789abcdef0123456789abcdef012345678 | false
            non hex           | 0123456789abcdef0123456789abcdef0123456z | false
            uppercase hex accepted | 0123456789ABCDEF0123456789ABCDEF01234567 | true
            """)
    void isCommitId_rejectsMalformed(String sha, boolean expectCommitId) {
        assertThat(GitShas.isCommitId(sha))
                .as("sha=%s", sha)
                .isEqualTo(expectCommitId);
    }

    @Test
    void isCommitId_rejectsNullOrEmpty() {
        assertFalse(GitShas.isCommitId(null));
        assertFalse(GitShas.isCommitId(""));
    }
}
