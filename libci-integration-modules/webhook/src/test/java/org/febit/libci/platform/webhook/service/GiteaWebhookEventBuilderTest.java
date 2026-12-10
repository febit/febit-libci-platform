/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.service;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.common.domain.git.GitInstanceKind;
import org.febit.libci.platform.common.domain.git.event.EventContext;
import org.febit.libci.platform.common.domain.git.event.GitEvent;
import org.febit.libci.platform.common.domain.git.event.GitEventKind;
import org.febit.libci.platform.common.domain.git.event.MergeRequestEvent;
import org.febit.libci.platform.common.domain.git.event.MergeRequestState;
import org.febit.libci.platform.common.domain.git.event.PushEvent;
import org.febit.libci.platform.common.domain.git.event.TagEvent;
import org.febit.libci.platform.common.git.GitShas;
import org.febit.libci.platform.common.util.LimitedInputStream;
import org.febit.libci.platform.webhook.WebhookErrors;
import org.febit.libci.platform.webhook.model.GitEventOutcome;
import org.febit.libci.platform.webhook.model.GitEventStage;
import org.febit.libci.platform.webhook.model.GitWebhookSubscription;
import org.febit.libci.platform.webhook.model.RepoBinding;
import org.febit.libci.platform.webhook.model.gitea.GiteaCommit;
import org.febit.libci.platform.webhook.model.gitea.GiteaEvent;
import org.febit.libci.platform.webhook.model.gitea.GiteaEventKind;
import org.febit.libci.platform.webhook.model.gitea.GiteaForkEvent;
import org.febit.libci.platform.webhook.model.gitea.GiteaPRRef;
import org.febit.libci.platform.webhook.model.gitea.GiteaPullRequest;
import org.febit.libci.platform.webhook.model.gitea.GiteaPullRequestAction;
import org.febit.libci.platform.webhook.model.gitea.GiteaPullRequestEvent;
import org.febit.libci.platform.webhook.model.gitea.GiteaRepoCreateEvent;
import org.febit.libci.platform.webhook.model.gitea.GiteaRepoDeleteEvent;
import org.febit.libci.platform.webhook.model.gitea.GiteaRepoPushEvent;
import org.febit.libci.platform.webhook.model.gitea.GiteaRepository;
import org.febit.libci.platform.webhook.model.gitea.GiteaUser;
import org.febit.libci.platform.webhook.model.gitea.GiteaWebhookDelivery;
import org.febit.libci.platform.webhook.repository.GitRepoRepo;
import org.febit.libci.platform.webhook.service.GiteaWebhookEventBuilder.StageResult;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Path;
import jakarta.validation.Validator;
import org.jspecify.annotations.Nullable;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GiteaWebhookEventBuilderTest {

    private static final long WEBHOOK_ID = 42L;
    private static final long PROJECT_ID = 7L;
    private static final long SOURCE_REPO_ID = 9L;
    private static final Long REPO_ID = 9101L;
    private static final String BOUND_PATH = "group/repo";
    private static final String DELIVERY_ID = "delivery-1";
    private static final int PAYLOAD_LIMIT = 16;

    private static final String PUSH_BODY = """
            {"ref":"refs/heads/main","before":"aaa","after":"bbb","total_commits":1,
             "repository":{"id":9,"name":"repo","full_name":"group/repo","private":false,
               "owner":{"id":2,"login":"group"},"html_url":"https://git.example.com/group/repo",
               "clone_url":"https://git.example.com/group/repo.git",
               "ssh_url":"git@git.example.com:group/repo.git","default_branch":"main","description":"",
               "created_at":"2026-01-01T00:00:00Z","updated_at":"2026-01-01T00:00:00Z"},
             "sender":{"id":1,"login":"alice","full_name":"Alice","email":"alice@example.com",
               "avatar_url":"https://git.example.com/avatars/1","html_url":"https://git.example.com/alice"}}
            """;

    @Mock
    private Validator validator;
    @Mock
    private GitRepoRepo repoRepo;
    @InjectMocks
    private GiteaWebhookEventBuilder builder;

    private static GiteaUser user() {
        return GiteaUser.builder().id(1L).login("alice").build();
    }

    private static GiteaRepository repository() {
        return GiteaRepository.builder()
                .id(SOURCE_REPO_ID)
                .name("repo")
                .fullName(BOUND_PATH)
                .private_(false)
                .defaultBranch("main")
                .htmlUrl("https://git.example.com/group/repo")
                .description("")
                .build();
    }

    private static GiteaPRRef prRef(String ref, String sha) {
        return GiteaPRRef.builder().ref(ref).sha(sha).label(ref).repoId(SOURCE_REPO_ID).build();
    }

    private static GiteaPullRequest pullRequest(boolean merged) {
        return pullRequest(merged, null);
    }

    private static GiteaPullRequest pullRequest(boolean merged, @Nullable String mergeCommitSha) {
        return GiteaPullRequest.builder()
                .id(11L)
                .number(3L)
                .title("Add feature")
                .state(merged ? "closed" : "open")
                .merged(merged)
                .mergedAt(merged ? Instant.parse("2026-09-17T00:00:00Z") : null)
                .mergeCommitSha(mergeCommitSha)
                .mergeable(true)
                .draft(false)
                .isLocked(false)
                .comments(0L)
                .base(prRef("main", "base-sha"))
                .head(prRef("feature/x", "head-sha"))
                .build();
    }

    private static GiteaPullRequest pullRequestWith(@Nullable String state, boolean merged) {
        return GiteaPullRequest.builder()
                .id(11L)
                .number(3L)
                .title("Add feature")
                .state(state)
                .merged(merged)
                .base(prRef("main", "base-sha"))
                .head(prRef("feature/x", "head-sha"))
                .build();
    }

    private static GiteaPullRequestEvent pullRequestEvent(GiteaPullRequestAction action, GiteaPullRequest pr) {
        return GiteaPullRequestEvent.builder()
                .repository(repository())
                .sender(user())
                .action(action)
                .number(3L)
                .pullRequest(pr)
                .build();
    }

    private static GiteaCommit commit() {
        return GiteaCommit.builder()
                .id("tag-sha")
                .message("Release\n\nnotes")
                .build();
    }

    private static GiteaRepoCreateEvent createEvent(String refType, String ref, String sha) {
        return GiteaRepoCreateEvent.builder()
                .repository(repository())
                .sender(user())
                .refType(refType)
                .ref(ref)
                .sha(sha)
                .build();
    }

    private static GiteaRepoDeleteEvent deleteEvent(String refType, String ref) {
        return GiteaRepoDeleteEvent.builder()
                .repository(repository())
                .sender(user())
                .refType(refType)
                .ref(ref)
                .pusherType("user")
                .build();
    }

    private static GiteaRepoPushEvent pushEvent(String ref, String after, @Nullable GiteaCommit headCommit) {
        return pushEvent(ref, GitShas.ZERO, after, headCommit);
    }

    private static GiteaRepoPushEvent pushEvent(
            String ref, String before, String after, @Nullable GiteaCommit headCommit) {
        return GiteaRepoPushEvent.builder()
                .repository(repository())
                .sender(user())
                .ref(ref)
                .before(before)
                .after(after)
                .totalCommits(1)
                .commits(List.of())
                .headCommit(headCommit)
                .build();
    }

    private static GitWebhookSubscription subscription(boolean enabled) {
        return new GitWebhookSubscription(WEBHOOK_ID, REPO_ID, PROJECT_ID, enabled);
    }

    private static RepoBinding binding(String path, GitInstanceKind kind) {
        return new RepoBinding(REPO_ID, path, kind);
    }

    private static InputStream streamOf(String body) {
        return new ByteArrayInputStream(body.getBytes(StandardCharsets.UTF_8));
    }

    private static <T> T passed(StageResult<T> result) {
        if (result instanceof StageResult.Pass<T> pass) {
            return pass.product();
        }
        throw new AssertionError("expected a passed stage");
    }

    private static GitEventOutcome endedOutcome(StageResult<?> result) {
        if (result instanceof StageResult.End end) {
            return end.outcome();
        }
        throw new AssertionError("expected an ended stage");
    }

    private void givenValidPayload() {
        lenient().when(validator.validate(any())).thenReturn(Set.of());
    }

    /**
     * A live subscription bound to a Gitea repo whose path matches the payload.
     */
    private void givenBoundRepo() {
        givenValidPayload();
        lenient().when(repoRepo.findBindingById(REPO_ID))
                .thenReturn(binding(BOUND_PATH, GitInstanceKind.GITEA_CE));
        lenient().when(repoRepo.isProtectedRef(eq(REPO_ID), any())).thenReturn(false);
    }

    private void givenBinding(String path, GitInstanceKind kind) {
        when(repoRepo.findBindingById(REPO_ID)).thenReturn(binding(path, kind));
    }

    private GiteaWebhookDelivery request(String kind, String body) {
        return request(kind, body, subscription(true));
    }

    private GiteaWebhookDelivery request(String kind, String body, GitWebhookSubscription subscription) {
        return request(kind, streamOf(body), subscription);
    }

    private GiteaWebhookDelivery request(String kind, InputStream body) {
        return request(kind, body, subscription(true));
    }

    private GiteaWebhookDelivery request(String kind, InputStream body, GitWebhookSubscription subscription) {
        return GiteaWebhookDelivery.builder()
                .id(DELIVERY_ID)
                .subscription(subscription)
                .eventType(kind)
                .content(body)
                .build();
    }

    private @Nullable GitEvent translateOne(GiteaEvent event) {
        return translateOne(event, false);
    }

    private @Nullable GitEvent translateOne(GiteaEvent event, boolean protectedRef) {
        lenient().when(repoRepo.isProtectedRef(eq(REPO_ID), any())).thenReturn(protectedRef);
        var parsed = new GiteaWebhookEventBuilder.EventSource(
                DELIVERY_ID, subscription(true),
                binding(BOUND_PATH, GitInstanceKind.GITEA_CE),
                event
        );
        var result = builder.translate(parsed);
        return result instanceof StageResult.End ? null : passed(result);
    }

    @Nested
    class Pipeline {

        @Test
        void acceptsTranslatedEventForDispatch() {
            givenBoundRepo();

            var outcome = builder.build(request("push", PUSH_BODY));

            var accepted = assertInstanceOf(GitEventOutcome.Accepted.class, outcome);
            assertThat(accepted.event()).isInstanceOfSatisfying(PushEvent.class, e -> {
                assertEquals("refs/heads/main", e.ref());
                assertEquals(PROJECT_ID, e.context().projectId());
            });
        }

        @Test
        void endsWithDisabledWhenTheSubscriptionIsDisabled() {
            givenBoundRepo();

            var outcome = builder.build(request("push", PUSH_BODY, subscription(false)));

            var disabled = assertInstanceOf(GitEventOutcome.Disabled.class, outcome);
            // A disabled delivery still owns its event: the delivery log needs the context.
            assertNotNull(disabled.event());
            var context = disabled.event().context();
            assertEquals(DELIVERY_ID, context.deliveryId());
            assertEquals(GiteaEventKind.PUSH.value(), context.originalKind());
            assertEquals(WEBHOOK_ID, context.webhookId());
        }

        @Test
        void rejectsPayloadFromAnotherRepository() {
            givenBoundRepo();
            givenBinding("group/other", GitInstanceKind.GITEA_CE);

            var outcome = builder.build(request("push", PUSH_BODY));

            var rejected = assertInstanceOf(GitEventOutcome.Rejected.class, outcome);
            assertEquals(WebhookErrors.WEBHOOK_BOUND_MISMATCH, rejected.error());
            assertEquals("token bound to group/other is not valid for " + BOUND_PATH, rejected.detail());
        }

        @Test
        void acceptsPathDifferingOnlyInCaseAndOuterSlashes() {
            givenBoundRepo();
            givenBinding("/Group/Repo/", GitInstanceKind.GITEA_CE);

            var accepted = assertInstanceOf(
                    GitEventOutcome.Accepted.class, builder.build(request("push", PUSH_BODY)));
            assertNotNull(accepted.event());
        }

        @Test
        void dropsDeliveryWhenBoundRepoIsGone() {
            givenBoundRepo();
            when(repoRepo.findBindingById(REPO_ID)).thenReturn(null);

            var outcome = builder.build(request("push", PUSH_BODY));

            var ignored = assertInstanceOf(GitEventOutcome.Ignored.class, outcome);
            assertEquals("repo not found: " + REPO_ID, ignored.detail());
        }

        @Test
        void dropsDeliveryWhenRepoIsNotOnAGiteaInstance() {
            givenBoundRepo();
            givenBinding(BOUND_PATH, GitInstanceKind.GITHUB);

            var outcome = builder.build(request("push", PUSH_BODY));

            var ignored = assertInstanceOf(GitEventOutcome.Ignored.class, outcome);
            assertEquals("Webhook repository is not hosted on a supported Git service", ignored.detail());
        }

        @Test
        void endsAtParseBeforeTheRepoLookup() {
            var outcome = builder.build(request("push", "{invalid"));

            var rejected = assertInstanceOf(GitEventOutcome.Rejected.class, outcome);
            assertEquals(WebhookErrors.WEBHOOK_PAYLOAD_INVALID, rejected.error());
            assertEquals(GitEventStage.PARSE, rejected.stage());
            verifyNoInteractions(repoRepo);
        }
    }

    @Nested
    class Parse {

        @Test
        void rejectsPayloadThatOutgrowsTheBoundedStream() {
            var limited = new LimitedInputStream(streamOf(" ".repeat(PAYLOAD_LIMIT + 1)), PAYLOAD_LIMIT);

            var result = builder.parse(request("push", limited));

            var rejected = assertInstanceOf(GitEventOutcome.Rejected.class, endedOutcome(result));
            assertEquals(WebhookErrors.WEBHOOK_PAYLOAD_TOO_LARGE, rejected.error());
        }

        @Test
        void rejectsMalformedJson() {
            var result = builder.parse(request("push", "{not-json"));

            var rejected = assertInstanceOf(GitEventOutcome.Rejected.class, endedOutcome(result));
            assertEquals(WebhookErrors.WEBHOOK_PAYLOAD_INVALID, rejected.error());
            assertEquals("invalid payload json: push", rejected.detail());
        }

        @Test
        void rejectsNullJson() {
            var result = builder.parse(request("push", "null"));

            var rejected = assertInstanceOf(GitEventOutcome.Rejected.class, endedOutcome(result));
            assertEquals(WebhookErrors.WEBHOOK_PAYLOAD_INVALID, rejected.error());
        }

        @Test
        void rejectsPayloadThatFailsValidation() {
            var path = mock(Path.class);
            when(path.toString()).thenReturn("repository");
            ConstraintViolation<?> violation = mock(ConstraintViolation.class);
            when(violation.getPropertyPath()).thenReturn(path);
            when(violation.getMessage()).thenReturn("must not be null");
            doReturn(Set.of(violation)).when(validator).validate(any());

            var result = builder.parse(request("push", PUSH_BODY));

            var rejected = assertInstanceOf(GitEventOutcome.Rejected.class, endedOutcome(result));
            assertEquals(WebhookErrors.WEBHOOK_PAYLOAD_INVALID, rejected.error());
            assertEquals("Payload contains invalid fields", rejected.detail());
        }

        @Test
        void handsKindAndPayloadToTheNextStage() {
            var result = builder.parse(request("push", PUSH_BODY));

            assertEquals(GiteaEventKind.PUSH, passed(result).eventKind());
            assertThat(passed(result)).isInstanceOf(GiteaRepoPushEvent.class);
        }

        @Test
        void ignoresPing() {
            var result = builder.parse(request("ping", ""));

            var ignored = assertInstanceOf(GitEventOutcome.Ignored.class, endedOutcome(result));
            assertEquals("unsupported or ping event: ping", ignored.detail());
        }

        @Test
        void ignoresUnsupportedEventType() {
            var result = builder.parse(request("some_new_event", "{}"));

            var ignored = assertInstanceOf(GitEventOutcome.Ignored.class, endedOutcome(result));
            assertEquals("unsupported or ping event: some_new_event", ignored.detail());
        }
    }

    @Nested
    class Bind {

        @Test
        void handsTheRepoBindingToTheTranslation() {
            when(repoRepo.findBindingById(REPO_ID)).thenReturn(binding(BOUND_PATH, GitInstanceKind.GITEA_CE));

            var result = builder.bind(
                    subscription(true),
                    pushEvent("refs/heads/main", "c1", null)
            );

            assertEquals(BOUND_PATH, passed(result).path());
            assertEquals(GitInstanceKind.GITEA_CE, passed(result).kind());
        }

        @Test
        void rejectsPayloadPathThatDiffers() {
            when(repoRepo.findBindingById(REPO_ID)).thenReturn(binding("group/other", GitInstanceKind.GITEA_CE));

            var result = builder.bind(
                    subscription(true),
                    pushEvent("refs/heads/main", "c1", null)
            );

            var rejected = assertInstanceOf(GitEventOutcome.Rejected.class, endedOutcome(result));
            assertEquals(WebhookErrors.WEBHOOK_BOUND_MISMATCH, rejected.error());
        }
    }

    @Nested
    class Translate {

        @Test
        void mergeRequestCarriesTargetAndSourceRefsAndState() {
            var event = (MergeRequestEvent) translateOne(
                    pullRequestEvent(GiteaPullRequestAction.CLOSED, pullRequest(true)));

            assertEquals(MergeRequestState.MERGED, event.state());
            assertEquals("refs/heads/main", event.target().ref());
            assertEquals("refs/heads/feature/x", event.source().ref());
        }

        @Test
        void branchPushMapsToPush() {
            var event = (PushEvent) translateOne(pushEvent("refs/heads/main", "c1", null));

            assertNotNull(event);
            assertEquals(GitEventKind.PUSH, event.kind());
            assertEquals("refs/heads/main", event.ref());
            assertEquals("c1", event.branch().sha());
        }

        @Test
        void tagPushMapsToTagCreated() {
            var event = (TagEvent) translateOne(pushEvent("refs/tags/v1.0", "tag-sha", null));

            assertNotNull(event);
            assertEquals(GitEventKind.TAG_CREATED, event.kind());
            assertEquals("refs/tags/v1.0", event.ref());
            assertEquals("tag-sha", event.tag().sha());
        }

        @Test
        void tagPushCarriesHeadCommit() {
            var event = (TagEvent) translateOne(pushEvent("refs/tags/v1.0", "tag-sha", commit()));

            assertNotNull(event);
            assertNotNull(event.headCommit());
            assertEquals("Release\n\nnotes", event.headCommit().message());
        }

        @Test
        void tagDeletePushMapsToTagRemoved() {
            var event = (TagEvent) translateOne(pushEvent("refs/tags/v1.0", "tag-sha", GitShas.ZERO, null));

            assertNotNull(event);
            assertEquals(GitEventKind.TAG_REMOVED, event.kind());
            assertNull(event.tag().sha());
        }

        @Test
        void noopPushWithAllZeroShasIsDropped() {
            var result = builder.translate(new GiteaWebhookEventBuilder.EventSource(
                    DELIVERY_ID, subscription(true),
                    binding(BOUND_PATH, GitInstanceKind.GITEA_CE),
                    pushEvent("refs/heads/main", GitShas.ZERO, GitShas.ZERO, null)
            ));

            var ignored = assertInstanceOf(GitEventOutcome.Ignored.class, endedOutcome(result));
            assertEquals("no event: push", ignored.detail());
        }

        @Test
        void branchDeletePushKeepsPushWithoutCommit() {
            var event = (PushEvent) translateOne(pushEvent("refs/heads/feature/x", "c1", GitShas.ZERO, null));

            assertNotNull(event);
            assertEquals(GitEventKind.PUSH, event.kind());
            assertNull(event.branch().sha());
            assertFalse(event.triggerable());
        }

        @Test
        void tagCreatedEventMapsToTagCreated() {
            var event = (TagEvent) translateOne(createEvent("tag", "v1.0", "tag-sha"));

            assertNotNull(event);
            assertEquals(GitEventKind.TAG_CREATED, event.kind());
            assertEquals("refs/tags/v1.0", event.ref());
            assertEquals("tag-sha", event.tag().sha());
        }

        @Test
        void unsupportedGiteaEventEndsAsIgnored() {
            var fork = GiteaForkEvent.builder()
                    .forkee(repository())
                    .repository(repository())
                    .sender(user())
                    .build();

            var result = builder.translate(new GiteaWebhookEventBuilder.EventSource(
                    DELIVERY_ID, subscription(true),
                    binding(BOUND_PATH, GitInstanceKind.GITEA_CE),
                    fork
            ));

            var ignored = assertInstanceOf(GitEventOutcome.Ignored.class, endedOutcome(result));
            assertEquals("no event: " + GiteaEventKind.FORK.value(), ignored.detail());
        }

        @Test
        void branchCreatedEventIsDropped() {
            var result = builder.translate(new GiteaWebhookEventBuilder.EventSource(
                    DELIVERY_ID, subscription(true),
                    binding(BOUND_PATH, GitInstanceKind.GITEA_CE),
                    createEvent("branch", "feature/x", "c1")
            ));

            var ignored = assertInstanceOf(GitEventOutcome.Ignored.class, endedOutcome(result));
            assertEquals("no event: create", ignored.detail());
        }

        @Test
        void tagDeletedEventMapsToTagRemoved() {
            var event = (TagEvent) translateOne(deleteEvent("tag", "v1.0"));

            assertNotNull(event);
            assertEquals(GitEventKind.TAG_REMOVED, event.kind());
            assertEquals("refs/tags/v1.0", event.ref());
            assertNull(event.tag().sha());
        }

        @Test
        void branchDeletedEventMapsToDeletePush() {
            var event = (PushEvent) translateOne(deleteEvent("branch", "feature/x"));

            assertNotNull(event);
            assertEquals(GitEventKind.PUSH, event.kind());
            assertEquals("refs/heads/feature/x", event.ref());
            assertNull(event.branch().sha());
            // Nothing to build: no commit, no commits, not forced.
            assertNull(event.headCommit());
            assertEquals(0, event.totalCommits());
            assertFalse(event.forced());
        }

        @Test
        void pushDeletingTheBranchCarriesNoHeadCommit() {
            var event = (PushEvent) translateOne(pushEvent("refs/heads/feature/x", "c1", GitShas.ZERO, null));

            assertNull(event.headCommit());
            assertFalse(event.forced());
        }

        @Test
        void pushCarriesItsHeadCommit() {
            var event = (PushEvent) translateOne(pushEvent("refs/heads/main", "c1", commit()));

            assertNotNull(event.headCommit());
            assertEquals("Release\n\nnotes", event.headCommit().message());
        }

        @Test
        void mergeRequestCarriesItsPayloadFields() {
            var event = (MergeRequestEvent) translateOne(
                    pullRequestEvent(GiteaPullRequestAction.OPENED, pullRequest(false)));

            assertEquals(11L, event.id());
            assertEquals(3L, event.iid());
            assertEquals("Add feature", event.title());
            assertEquals(MergeRequestState.OPEN, event.state());
            assertFalse(event.draft());
            assertNull(event.mergeCommitSha());
        }

        @Test
        void contextCarriesThePlatformRepositoryAndProvider() {
            var event = (PushEvent) translateOne(pushEvent("refs/heads/main", "c1", null));

            var context = event.context();
            assertEquals(GitInstanceKind.GITEA_CE, context.provider());
            // The platform repo id, never the native one from the payload.
            assertEquals(REPO_ID, context.repository().id());
            assertEquals(BOUND_PATH, context.repository().fullPath());
            assertEquals(WEBHOOK_ID, context.webhookId());
            assertEquals(PROJECT_ID, context.projectId());
            assertEquals(DELIVERY_ID, context.deliveryId());
            assertEquals(GiteaEventKind.PUSH.value(), context.originalKind());
            assertEquals(EventContext.V1, context.version());
        }

        @Test
        void protectedRefFlowsIntoAProtectedContext() {
            var event = (PushEvent) translateOne(pushEvent("refs/heads/main", "c1", null), true);

            assertTrue(event.context().protectedContext());
        }

        /**
         * Merge requests are never a protected context, even on a protected target branch.
         */
        @Test
        void mergeRequestIsNeverAProtectedContext() {
            var event = (MergeRequestEvent) translateOne(
                    pullRequestEvent(GiteaPullRequestAction.OPENED, pullRequest(false)), true);

            assertFalse(event.context().protectedContext());
        }

        @Test
        void sameDeliveryAndActionDeriveTheSameEventId() {
            var first = translateOne(pushEvent("refs/heads/main", "c1", null));
            var second = translateOne(pushEvent("refs/heads/main", "c1", null));

            assertEquals(first.context().traceId(), second.context().traceId());
        }

        @TableTest("""
                Scenario                    | action       | merged | mergeSha   | expectNull | expectAction          | expectMergeCommit
                closed and merged           | CLOSED       | true   |            | false      | MERGE_REQUEST_MERGED  |
                closed and merged keeps sha | CLOSED       | true   | mergeSha   | false      | MERGE_REQUEST_MERGED  | mergeSha
                opened drops preview sha    | OPENED       | false  | previewSha | false      | MERGE_REQUEST_OPENED  |
                closed but unmerged ignored | CLOSED       | false  |            | true       |                       |
                reopened ignored            | REOPENED     | false  |            | true       |                       |
                opened                      | OPENED       | false  |            | false      | MERGE_REQUEST_OPENED  |
                edited                      | EDITED       | false  |            | false      | MERGE_REQUEST_UPDATED |
                synchronized                | SYNCHRONIZED | false  |            | false      | MERGE_REQUEST_UPDATED |
                """)
        void translatesPullRequest(GiteaPullRequestAction action, boolean merged, String mergeSha,
                                   boolean expectNull, GitEventKind expectAction, String expectMergeCommit) {
            var event = translateOne(pullRequestEvent(action, pullRequest(merged, mergeSha)));
            var context = "action=%s merged=%s mergeSha=%s".formatted(action, merged, mergeSha);
            if (expectNull) {
                assertThat(event).as(context).isNull();
                return;
            }
            var mr = (MergeRequestEvent) event;
            assertThat(mr.kind()).as(context).isEqualTo(expectAction);
            assertThat(mr.mergeCommitSha()).as(context).isEqualTo(expectMergeCommit);
        }

        @TableTest("""
                Scenario            | action | state  | merged | expectState
                state absent        | OPENED |        | false  |
                open                | OPENED | open   | false  | OPEN
                closed but unmerged | EDITED | closed | false  | CLOSED
                unknown state       | OPENED | locked | false  |
                """)
        void mapsMergeRequestState(GiteaPullRequestAction action, @Nullable String state, boolean merged,
                                   @Nullable String expectState) {
            var event = (MergeRequestEvent) translateOne(pullRequestEvent(action, pullRequestWith(state, merged)));

            var expected = expectState == null || expectState.isBlank() ? null : MergeRequestState.valueOf(expectState);
            assertThat(event.state()).as("action=%s state=%s merged=%s", action, state, merged).isEqualTo(expected);
        }
    }
}
