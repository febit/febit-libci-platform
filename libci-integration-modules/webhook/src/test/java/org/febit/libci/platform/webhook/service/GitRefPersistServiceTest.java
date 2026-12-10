/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.git.GitInstanceKind;
import org.febit.libci.platform.common.domain.git.GitRefKind;
import org.febit.libci.platform.common.domain.git.event.*;
import org.febit.libci.platform.jmodel.po.GitRefPO;
import org.febit.libci.platform.webhook.repository.GitCommitRepo;
import org.febit.libci.platform.webhook.repository.GitRefRepo;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentCaptor.forClass;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class GitRefPersistServiceTest {

    private static final Long REPO_ID = 9101L;
    private static final long WEBHOOK_ID = 42L;
    private static final long PROJECT_ID = 7L;

    @Mock
    private GitCommitRepo commitRepo;
    @Mock
    private GitRefRepo refRepo;

    @InjectMocks
    private GitRefPersistService service;

    private static EventContext context(GitEventKind action) {
        return context(action, PROJECT_ID);
    }

    private static EventContext context(GitEventKind action, @Nullable Long projectId) {
        return EventContext.builder()
                .traceId(UUID.randomUUID())
                .deliveryId("delivery-1")
                .version(EventContext.V1)
                .provider(GitInstanceKind.GITEA_CE)
                .repository(Repository.builder()
                        .id(REPO_ID)
                        .fullPath("group/repo")
                        .visibility(RepoVisibility.PUBLIC)
                        .build())
                .webhookId(WEBHOOK_ID)
                .projectId(projectId)
                .sender(EventActor.builder().id(1L).login("alice").build())
                .action(action)
                .protectedContext(false)
                .build();
    }

    private static PushEvent push(String ref, @Nullable String sha, @Nullable Commit head) {
        return push(context(GitEventKind.PUSH), ref, sha, head);
    }

    private static PushEvent push(EventContext context, String ref, @Nullable String sha, @Nullable Commit head) {
        return PushEvent.builder()
                .context(context)
                .branch(new Ref(ref, sha))
                .before(null)
                .forced(false)
                .totalCommits(head == null ? 0 : 1)
                .headCommit(head)
                .build();
    }

    private static TagEvent tag(String ref, @Nullable String sha) {
        return tag(ref, sha, null);
    }

    private static TagEvent tag(String ref, @Nullable String sha, @Nullable Commit headCommit) {
        return TagEvent.builder()
                .context(context(sha == null ? GitEventKind.TAG_REMOVED : GitEventKind.TAG_CREATED))
                .tag(new Ref(ref, sha))
                .headCommit(headCommit)
                .build();
    }

    private static Commit headCommit() {
        return Commit.builder()
                .id("c0ffee")
                .message("Fix the thing\n\nDetails.")
                .committer(new CommitAuthor("Alice", "alice@example.com", "alice"))
                .timestamp(Instant.parse("2026-09-16T08:00:00Z"))
                .added(List.of("a.txt"))
                .build();
    }

    private GitRefPO captureUpsertedRef() {
        var captor = forClass(GitRefPO.class);
        verify(refRepo).upsert(captor.capture());
        return captor.getValue();
    }

    @Test
    void pushArchivesHeadCommitAndBranch() {
        var head = headCommit();

        service.handle(push("refs/heads/main", "c0ffee", head));

        verify(commitRepo).upsert(REPO_ID, head);
        var po = captureUpsertedRef();
        assertEquals(REPO_ID, po.getRepoId());
        assertEquals(PROJECT_ID, po.getProjectId());
        assertEquals(GitRefKind.BRANCH, po.getKind());
        assertEquals("main", po.getName());
        assertEquals("c0ffee", po.getCommitSha());
        assertEquals("Fix the thing", po.getCommitTitle());
        assertEquals("Alice", po.getCommitAuthor());
        assertEquals(Instant.parse("2026-09-16T08:00:00Z"), po.getCommittedAt());
    }

    @Test
    void tagPushArchivesTag() {
        service.handle(push("refs/tags/v1.0", "c0ffee", null));

        var po = captureUpsertedRef();
        assertEquals(GitRefKind.TAG, po.getKind());
        assertEquals("v1.0", po.getName());
        assertEquals("c0ffee", po.getCommitSha());
    }

    @Test
    void pushDeletingRefRemovesIt() {
        service.handle(push("refs/heads/main", null, null));

        verify(refRepo).deleteRef(REPO_ID, GitRefKind.BRANCH, "main");
        verify(refRepo, never()).upsert(any(GitRefPO.class));
    }

    @Test
    void pushWithUnclassifiableRefSkipsRef() {
        var head = headCommit();

        service.handle(push("HEAD", "c0ffee", head));

        verify(commitRepo).upsert(REPO_ID, head);
        verify(refRepo, never()).upsert(any(GitRefPO.class));
        verify(refRepo, never()).deleteRef(any(), any(), any());
    }

    @Test
    void tagRemovedRemovesRef() {
        service.handle(tag("refs/tags/v1.0", null));

        verify(refRepo).deleteRef(REPO_ID, GitRefKind.TAG, "v1.0");
    }

    @Test
    void tagCreatedArchivesRef() {
        service.handle(tag("refs/tags/v1.0", "c0ffee"));

        var po = captureUpsertedRef();
        assertEquals(GitRefKind.TAG, po.getKind());
        assertEquals("v1.0", po.getName());
        assertEquals("c0ffee", po.getCommitSha());
    }

    @Test
    void tagCreatedArchivesRefWithCommitInfo() {
        service.handle(tag("refs/tags/v1.0", "c0ffee", headCommit()));

        var po = captureUpsertedRef();
        assertEquals(GitRefKind.TAG, po.getKind());
        assertEquals("Fix the thing", po.getCommitTitle());
        assertEquals("Alice", po.getCommitAuthor());
    }

    @Test
    void eventWithoutProjectSkipsRefArchiveButKeepsCommit() {
        var head = headCommit();

        service.handle(push(context(GitEventKind.PUSH, null), "refs/heads/main", "c0ffee", head));

        verify(commitRepo).upsert(REPO_ID, head);
        verify(refRepo, never()).upsert(any(GitRefPO.class));
    }
}
