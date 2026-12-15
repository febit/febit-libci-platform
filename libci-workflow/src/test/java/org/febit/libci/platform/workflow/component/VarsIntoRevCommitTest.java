/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.component;

import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.revwalk.RevCommit;
import org.junit.jupiter.api.Test;

import org.febit.libci.engine.predefined.Predefined;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class VarsIntoRevCommitTest {

    private static final String SHA =
            "0123456789abcdef0123456789abcdef01234567";
    private static final String PARENT_SHA =
            "abcdef0123456789abcdef0123456789abcdef01";

    private static RevCommit commitWith(PersonIdent author, RevCommit[] parents) {
        var commit = mock(RevCommit.class);
        when(commit.getName()).thenReturn(SHA);
        when(commit.getFullMessage()).thenReturn("Subject line\n\nBody detail here");
        when(commit.getAuthorIdent()).thenReturn(author);
        when(commit.getParents()).thenReturn(parents);
        return commit;
    }

    private static PersonIdent author(Instant when) {
        var author = mock(PersonIdent.class);
        when(author.getName()).thenReturn("John Doe");
        when(author.getEmailAddress()).thenReturn("john@example.com");
        when(author.getWhenAsInstant()).thenReturn(when);
        return author;
    }

    @Test
    void intoRevCommit_injectsShaMessageAndAuthor() {
        var when = Instant.parse("2024-01-02T03:04:05Z");
        var vars = Vars.initial();

        Vars.into(vars, commitWith(author(when), new RevCommit[0]));

        assertEquals(SHA, Predefined.CI_COMMIT_SHA.get(vars));
        assertEquals(SHA.substring(0, 8), Predefined.CI_COMMIT_SHORT_SHA.get(vars));
        assertEquals(when.toString(), String.valueOf(Predefined.CI_COMMIT_TIMESTAMP.get(vars)));

        assertEquals("Subject line\n\nBody detail here", Predefined.CI_COMMIT_MESSAGE.get(vars));
        assertEquals("Subject line", Predefined.CI_COMMIT_TITLE.get(vars));
        assertEquals("Body detail here", Predefined.CI_COMMIT_DESCRIPTION.get(vars));

        assertEquals("John Doe <john@example.com>", Predefined.CI_COMMIT_AUTHOR.get(vars));
        assertEquals("john@example.com", Predefined.CI_COMMIT_AUTHOR_EMAIL.get(vars));
        assertEquals("John Doe", Predefined.CI_COMMIT_AUTHOR_NAME.get(vars));

        assertEquals("0000000000000000000000000000000000000000", Predefined.CI_COMMIT_BEFORE_SHA.get(vars));
    }

    @Test
    void intoRevCommit_beforeShaFromFirstParent() {
        var parent = mock(RevCommit.class);
        when(parent.getName()).thenReturn(PARENT_SHA);
        var vars = Vars.initial();

        Vars.into(vars, commitWith(author(Instant.EPOCH), new RevCommit[]{parent}));

        assertEquals(PARENT_SHA, Predefined.CI_COMMIT_BEFORE_SHA.get(vars));
    }

    /**
     * {@code git commit --allow-empty-message} is legal. commons-lang answers {@code null} for the split of an empty
     * message, and indexing that used to fail the whole trigger.
     */
    @Test
    void intoRevCommit_toleratesAnEmptyMessage() {
        var person = author(Instant.EPOCH);
        var commit = mock(RevCommit.class);
        when(commit.getName()).thenReturn(SHA);
        when(commit.getFullMessage()).thenReturn("");
        when(commit.getAuthorIdent()).thenReturn(person);
        when(commit.getParents()).thenReturn(new RevCommit[0]);
        var vars = Vars.initial();

        Vars.into(vars, commit);

        assertEquals("", Predefined.CI_COMMIT_TITLE.get(vars));
        assertEquals("", Predefined.CI_COMMIT_DESCRIPTION.get(vars));
    }

    @Test
    void intoRevCommit_doesNotOverwritePresetBeforeSha() {
        var vars = Vars.initial();
        Predefined.CI_COMMIT_BEFORE_SHA.set(vars, "preset-value");

        Vars.into(vars, commitWith(author(Instant.EPOCH), new RevCommit[0]));

        assertEquals("preset-value", Predefined.CI_COMMIT_BEFORE_SHA.get(vars));
    }
}
