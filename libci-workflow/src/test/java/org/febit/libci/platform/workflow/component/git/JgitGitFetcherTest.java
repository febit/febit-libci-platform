/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.component.git;

import org.eclipse.jgit.api.Git;
import org.febit.lang.protocol.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JgitGitFetcherTest {

    private final JgitGitFetcher fetcher = new JgitGitFetcher();

    private static String initRepo(Path dir) throws Exception {
        try (Git git = Git.init().setDirectory(dir.toFile()).call()) {
            Files.writeString(dir.resolve("README.md"), "# test\n");
            git.add().addFilepattern("README.md").call();
            git.commit()
                    .setMessage("init")
                    .setAuthor("Test", "test@example.com")
                    .setCommitter("Test", "test@example.com")
                    .call();
            return git.getRepository().getBranch();
        }
    }

    @Test
    void normalizeRef_resolvesShortBranchToFullRef(@TempDir Path dir) throws Exception {
        String branch = initRepo(dir);
        String url = dir.toUri().toString();

        assertEquals("refs/heads/" + branch, fetcher.normalizeRef(url, branch, null));
    }

    @Test
    void normalizeRef_resolvesHeadToBranch(@TempDir Path dir) throws Exception {
        String branch = initRepo(dir);
        String url = dir.toUri().toString();

        assertEquals("refs/heads/" + branch, fetcher.normalizeRef(url, "HEAD", null));
    }

    @Test
    void normalizeRef_unknownRefReturnsNull(@TempDir Path dir) throws Exception {
        initRepo(dir);
        String url = dir.toUri().toString();

        assertNull(fetcher.normalizeRef(url, "no-such-ref", null));
    }

    @Test
    void normalizeRef_commitIdReturnedAsIsWithoutLookup(@TempDir Path dir) throws Exception {
        initRepo(dir);
        String url = dir.toUri().toString();
        String commitId = "0".repeat(40);

        assertEquals(commitId, fetcher.normalizeRef(url, commitId, null));
    }

    @Test
    void normalizeRef_nonGitPathThrowsSystemError(@TempDir Path dir) throws Exception {
        Path notRepo = Files.createTempFile(dir, "notrepo", ".txt");
        String url = notRepo.toUri().toString();

        assertThrows(BusinessException.class, () -> fetcher.normalizeRef(url, "main", null));
    }
}
