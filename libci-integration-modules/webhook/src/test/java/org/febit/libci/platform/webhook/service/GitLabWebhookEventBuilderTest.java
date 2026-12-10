/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.service;

import org.febit.lang.jackson.JacksonUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.git.GitInstanceKind;
import org.febit.libci.platform.common.domain.git.event.CommandEvent;
import org.febit.libci.platform.common.domain.git.event.GitEventKind;
import org.febit.libci.platform.common.domain.git.event.MergeRequestEvent;
import org.febit.libci.platform.common.domain.git.event.MergeRequestState;
import org.febit.libci.platform.common.domain.git.event.PushEvent;
import org.febit.libci.platform.common.domain.git.event.TagEvent;
import org.febit.libci.platform.common.git.GitShas;
import org.febit.libci.platform.webhook.model.GitEventOutcome;
import org.febit.libci.platform.webhook.model.GitWebhookSubscription;
import org.febit.libci.platform.webhook.model.RepoBinding;
import org.febit.libci.platform.webhook.model.gitlab.GitLabEventCommit;
import org.febit.libci.platform.webhook.model.gitlab.GitLabEventProject;
import org.febit.libci.platform.webhook.model.gitlab.GitLabEventRepository;
import org.febit.libci.platform.webhook.model.gitlab.GitLabEventUser;
import org.febit.libci.platform.webhook.model.gitlab.GitLabMergeRequestAction;
import org.febit.libci.platform.webhook.model.gitlab.GitLabMergeRequestAttributes;
import org.febit.libci.platform.webhook.model.gitlab.GitLabMergeRequestEvent;
import org.febit.libci.platform.webhook.model.gitlab.GitLabMergeRequestState;
import org.febit.libci.platform.webhook.model.gitlab.GitLabNoteAttributes;
import org.febit.libci.platform.webhook.model.gitlab.GitLabNoteEvent;
import org.febit.libci.platform.webhook.model.gitlab.GitLabNoteableType;
import org.febit.libci.platform.webhook.model.gitlab.GitLabPushEvent;
import org.febit.libci.platform.webhook.model.gitlab.GitLabWebhookDelivery;
import org.febit.libci.platform.webhook.repository.GitRepoRepo;

import jakarta.validation.Validator;
import org.jspecify.annotations.Nullable;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GitLabWebhookEventBuilderTest {

    private static final long WEBHOOK_ID = 42L;
    private static final long REPO_ID = 9101L;
    private static final long PROJECT_ID = 7L;
    private static final String SHA = "a1b2c3d4e5f6";
    private static final String PATH = "acme/demo";

    @Mock
    private Validator validator;
    @Mock
    private GitRepoRepo repoRepo;
    @InjectMocks
    private GitLabWebhookEventBuilder builder;

    private static GitWebhookSubscription subscription(boolean enabled) {
        return new GitWebhookSubscription(WEBHOOK_ID, REPO_ID, PROJECT_ID, enabled);
    }

    private static RepoBinding binding(String path, GitInstanceKind kind) {
        return new RepoBinding(REPO_ID, path, kind);
    }

    private static GitLabEventProject project() {
        return GitLabEventProject.builder()
                .id(11L)
                .pathWithNamespace(PATH)
                .webUrl("https://gitlab.example.com/acme/demo")
                .defaultBranch("main")
                .visibilityLevel(20)
                .build();
    }

    private static GitLabEventRepository repository() {
        return GitLabEventRepository.builder().name("demo").build();
    }

    private static GitLabEventUser user() {
        return GitLabEventUser.builder().id(1L).username("alice").name("Alice").build();
    }

    private static GitLabEventCommit commit(String sha) {
        return GitLabEventCommit.builder().id(sha).message("commit " + sha).build();
    }

    private static GitLabWebhookDelivery delivery(String eventType, Object payload) {
        var json = JacksonUtils.jsonify(payload);
        return GitLabWebhookDelivery.builder()
                .id("delivery-1")
                .subscription(subscription(true))
                .eventType(eventType)
                .content(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)))
                .build();
    }

    private static GitLabWebhookDelivery deliveryRaw(String eventType, String json) {
        return GitLabWebhookDelivery.builder()
                .id("delivery-1")
                .subscription(subscription(true))
                .eventType(eventType)
                .content(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)))
                .build();
    }

    private static @Nullable GitEventOutcome outcomeOf(GitLabWebhookEventBuilder builder, String type, Object payload) {
        return builder.build(delivery(type, payload));
    }

    @BeforeEach
    void setUp() {
        lenient().when(repoRepo.findBindingById(REPO_ID)).thenReturn(binding(PATH, GitInstanceKind.GITLAB_CE));
        lenient().when(repoRepo.isProtectedRef(eq(REPO_ID), anyString())).thenReturn(false);
    }

    @Test
    void pushMapsBranchRefAndSha() {
        var payload = GitLabPushEvent.builder()
                .objectKind("push")
                .eventName("push")
                .ref("refs/heads/main")
                .before(GitShas.ZERO)
                .after(SHA)
                .userId(1L)
                .userUsername("alice")
                .project(project())
                .repository(repository())
                .commits(List.of(commit(SHA)))
                .totalCommitsCount(1)
                .build();

        var outcome = outcomeOf(builder, "Push Hook", payload);

        var event = assertInstanceOf(PushEvent.class, assertInstanceOf(GitEventOutcome.Accepted.class, outcome).event());
        assertEquals(GitEventKind.PUSH, event.kind());
        assertEquals("refs/heads/main", event.ref());
        assertEquals(SHA, event.commitSha());
        assertEquals("push", event.context().originalKind());
    }

    @Test
    void tagPushUsesCheckoutSha() {
        var payload = GitLabPushEvent.builder()
                .objectKind("tag_push")
                .eventName("tag_push")
                .ref("refs/tags/v1.0.0")
                .before(GitShas.ZERO)
                .after(SHA)
                .checkoutSha(SHA)
                .userId(1L)
                .userUsername("alice")
                .project(project())
                .repository(repository())
                .commits(List.of())
                .totalCommitsCount(0)
                .build();

        var outcome = outcomeOf(builder, "Tag Push Hook", payload);

        var event = assertInstanceOf(TagEvent.class, assertInstanceOf(GitEventOutcome.Accepted.class, outcome).event());
        assertEquals(GitEventKind.TAG_CREATED, event.kind());
        assertEquals("refs/tags/v1.0.0", event.ref());
        assertEquals(SHA, event.commitSha());
    }

    @Test
    void tagPushDeletionMapsTagRemoved() {
        var payload = GitLabPushEvent.builder()
                .objectKind("tag_push")
                .ref("refs/tags/v1.0.0")
                .before(SHA)
                .after(GitShas.ZERO)
                .checkoutSha(GitShas.ZERO)
                .userId(1L)
                .project(project())
                .repository(repository())
                .build();

        var outcome = outcomeOf(builder, "Tag Push Hook", payload);

        var event = assertInstanceOf(TagEvent.class, assertInstanceOf(GitEventOutcome.Accepted.class, outcome).event());
        assertEquals(GitEventKind.TAG_REMOVED, event.kind());
        assertNull(event.commitSha());
    }

    @Test
    void branchPushDeletionHasNoCommitSha() {
        var payload = GitLabPushEvent.builder()
                .objectKind("push")
                .ref("refs/heads/feature")
                .before(SHA)
                .after(GitShas.ZERO)
                .userId(1L)
                .project(project())
                .repository(repository())
                .build();

        var outcome = outcomeOf(builder, "Push Hook", payload);

        var event = assertInstanceOf(PushEvent.class, assertInstanceOf(GitEventOutcome.Accepted.class, outcome).event());
        assertNull(event.commitSha());
        assertFalse(event.triggerable());
    }

    @Test
    void mergeRequestMapsOpenActionAndHeadSha() {
        var payload = GitLabMergeRequestEvent.builder()
                .objectKind("merge_request")
                .user(user())
                .project(project())
                .objectAttributes(GitLabMergeRequestAttributes.builder()
                        .id(100L)
                        .iid(2L)
                        .action(GitLabMergeRequestAction.OPEN)
                        .state(GitLabMergeRequestState.OPENED)
                        .sourceBranch("feature")
                        .targetBranch("main")
                        .lastCommit(commit(SHA))
                        .build())
                .build();

        var outcome = outcomeOf(builder, "Merge Request Hook", payload);

        var event = assertInstanceOf(
                MergeRequestEvent.class, assertInstanceOf(GitEventOutcome.Accepted.class, outcome).event());
        assertEquals(GitEventKind.MERGE_REQUEST_OPENED, event.kind());
        assertEquals("refs/heads/main", event.ref());
        assertEquals(SHA, event.source().sha());
        assertEquals(MergeRequestState.OPEN, event.state());
    }

    @Test
    void mergeRequestAcceptsDraftField() {
        var payload = GitLabMergeRequestEvent.builder()
                .objectKind("merge_request")
                .user(user())
                .project(project())
                .objectAttributes(GitLabMergeRequestAttributes.builder()
                        .id(100L)
                        .iid(2L)
                        .action(GitLabMergeRequestAction.OPEN)
                        .state(GitLabMergeRequestState.OPENED)
                        .sourceBranch("feature")
                        .targetBranch("main")
                        .draft(true)
                        .lastCommit(commit(SHA))
                        .build())
                .build();

        var outcome = outcomeOf(builder, "Merge Request Hook", payload);

        var event = assertInstanceOf(
                MergeRequestEvent.class, assertInstanceOf(GitEventOutcome.Accepted.class, outcome).event());
        assertTrue(event.draft());
    }

    @Test
    void mergeRequestUnmappedActionsAreIgnored() {
        var payload = GitLabMergeRequestEvent.builder()
                .objectKind("merge_request")
                .user(user())
                .project(project())
                .objectAttributes(GitLabMergeRequestAttributes.builder()
                        .id(100L)
                        .iid(2L)
                        .action(GitLabMergeRequestAction.APPROVED)
                        .state(GitLabMergeRequestState.OPENED)
                        .sourceBranch("feature")
                        .targetBranch("main")
                        .lastCommit(commit(SHA))
                        .build())
                .build();

        assertInstanceOf(GitEventOutcome.Ignored.class, outcomeOf(builder, "Merge Request Hook", payload));
    }

    @Test
    void mergeRequestMergedStateWinsWithoutMergeAction() {
        var payload = GitLabMergeRequestEvent.builder()
                .objectKind("merge_request")
                .user(user())
                .project(project())
                .objectAttributes(GitLabMergeRequestAttributes.builder()
                        .id(100L)
                        .iid(2L)
                        .state(GitLabMergeRequestState.MERGED)
                        .sourceBranch("feature")
                        .targetBranch("main")
                        .lastCommit(commit(SHA))
                        .mergeCommitSha(SHA)
                        .build())
                .build();

        var outcome = outcomeOf(builder, "Merge Request Hook", payload);

        var event = assertInstanceOf(
                MergeRequestEvent.class, assertInstanceOf(GitEventOutcome.Accepted.class, outcome).event());
        assertEquals(GitEventKind.MERGE_REQUEST_MERGED, event.kind());
        assertEquals(SHA, event.mergeCommitSha());
    }

    @Test
    void unmodeledMergeRequestFieldsAreIgnored() {
        var json = """
                {
                  "object_kind": "merge_request",
                  "user": {"id": 1, "username": "alice"},
                  "project": {"id": 11, "path_with_namespace": "acme/demo"},
                  "labels": [{"id": 1, "title": "Bug"}],
                  "changes": {"draft": {"previous": true, "current": false}},
                  "assignees": [{"id": 2, "username": "bob"}],
                  "reviewers": [{"id": 3, "username": "carol"}],
                  "object_attributes": {
                    "id": 100,
                    "iid": 2,
                    "action": "open",
                    "state": "opened",
                    "source_branch": "feature",
                    "target_branch": "main",
                    "last_commit": {"id": "%s"}
                  }
                }
                """.formatted(SHA);

        var outcome = builder.build(deliveryRaw("Merge Request Hook", json));

        assertInstanceOf(MergeRequestEvent.class, assertInstanceOf(GitEventOutcome.Accepted.class, outcome).event());
    }

    @Test
    void noteRetestMapsToCommandEvent() {
        var attrs = GitLabMergeRequestAttributes.builder()
                .id(100L)
                .iid(2L)
                .sourceBranch("feature")
                .targetBranch("main")
                .lastCommit(commit(SHA))
                .build();
        var payload = GitLabNoteEvent.builder()
                .objectKind("note")
                .user(user())
                .project(project())
                .objectAttributes(GitLabNoteAttributes.builder()
                        .id(200L)
                        .note("/retest")
                        .noteableType(GitLabNoteableType.MERGE_REQUEST)
                        .system(false)
                        .build())
                .mergeRequest(attrs)
                .build();

        var outcome = outcomeOf(builder, "Note Hook", payload);

        var event = assertInstanceOf(CommandEvent.class, assertInstanceOf(GitEventOutcome.Accepted.class, outcome).event());
        assertEquals(GitEventKind.COMMAND, event.kind());
        assertEquals("refs/heads/feature", event.ref());
        assertEquals(SHA, event.commitSha());
    }

    @Test
    void noteWithoutRetestIsIgnored() {
        var payload = GitLabNoteEvent.builder()
                .objectKind("note")
                .user(user())
                .project(project())
                .objectAttributes(GitLabNoteAttributes.builder()
                        .id(200L)
                        .note("looks good")
                        .noteableType(GitLabNoteableType.MERGE_REQUEST)
                        .system(false)
                        .build())
                .mergeRequest(GitLabMergeRequestAttributes.builder()
                        .id(100L)
                        .iid(2L)
                        .sourceBranch("feature")
                        .targetBranch("main")
                        .lastCommit(commit(SHA))
                        .build())
                .build();

        assertInstanceOf(GitEventOutcome.Ignored.class, outcomeOf(builder, "Note Hook", payload));
    }

    @Test
    void noteOnNonMergeRequestIsIgnored() {
        var payload = GitLabNoteEvent.builder()
                .objectKind("note")
                .user(user())
                .project(project())
                .objectAttributes(GitLabNoteAttributes.builder()
                        .id(200L)
                        .note("/retest")
                        .noteableType(GitLabNoteableType.ISSUE)
                        .system(false)
                        .build())
                .build();

        assertInstanceOf(GitEventOutcome.Ignored.class, outcomeOf(builder, "Note Hook", payload));
    }

    @Test
    void unsupportedEventTypeIsIgnored() {
        var outcome = outcomeOf(builder, "Deployment Hook", project());

        assertInstanceOf(GitEventOutcome.Ignored.class, outcome);
    }

    @Test
    void mismatchedObjectKindIsRejected() {
        var payload = GitLabPushEvent.builder()
                .objectKind("tag_push")
                .ref("refs/heads/main")
                .after(SHA)
                .userId(1L)
                .project(project())
                .repository(repository())
                .build();

        var outcome = outcomeOf(builder, "Push Hook", payload);

        assertInstanceOf(GitEventOutcome.Rejected.class, outcome);
    }

    @Test
    void mismatchedMergeRequestObjectKindIsRejected() {
        var payload = GitLabMergeRequestEvent.builder()
                .objectKind("note")
                .user(user())
                .project(project())
                .objectAttributes(GitLabMergeRequestAttributes.builder()
                        .id(100L)
                        .iid(2L)
                        .sourceBranch("feature")
                        .targetBranch("main")
                        .build())
                .build();

        assertInstanceOf(GitEventOutcome.Rejected.class, outcomeOf(builder, "Merge Request Hook", payload));
    }

    @Test
    void mismatchedNoteObjectKindIsRejected() {
        var payload = GitLabNoteEvent.builder()
                .objectKind("merge_request")
                .user(user())
                .project(project())
                .objectAttributes(GitLabNoteAttributes.builder()
                        .id(200L)
                        .note("/retest")
                        .build())
                .build();

        assertInstanceOf(GitEventOutcome.Rejected.class, outcomeOf(builder, "Note Hook", payload));
    }

    @Test
    void mismatchedBindingIsRejected() {
        when(repoRepo.findBindingById(REPO_ID)).thenReturn(binding("acme/other", GitInstanceKind.GITLAB_CE));
        var payload = GitLabPushEvent.builder()
                .objectKind("push")
                .ref("refs/heads/main")
                .after(SHA)
                .userId(1L)
                .project(project())
                .repository(repository())
                .build();

        var outcome = outcomeOf(builder, "Push Hook", payload);

        assertInstanceOf(GitEventOutcome.Rejected.class, outcome);
    }

    @Test
    void disabledSubscriptionStillOwnsEvent() {
        var payload = GitLabPushEvent.builder()
                .objectKind("push")
                .ref("refs/heads/main")
                .after(SHA)
                .userId(1L)
                .project(project())
                .repository(repository())
                .build();
        var json = JacksonUtils.jsonify(payload);
        var delivery = GitLabWebhookDelivery.builder()
                .id("delivery-1")
                .subscription(subscription(false))
                .eventType("Push Hook")
                .content(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)))
                .build();

        assertInstanceOf(GitEventOutcome.Disabled.class, builder.build(delivery));
    }
}
