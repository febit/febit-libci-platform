/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.service;

import org.febit.lang.jackson.JacksonUtils;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;

import org.febit.libci.platform.common.domain.git.event.EventContext;
import org.febit.libci.platform.common.domain.git.event.GitEvent;
import org.febit.libci.platform.common.domain.git.event.GitEventKind;
import org.febit.libci.platform.common.domain.git.event.MergeRequestEvent;
import org.febit.libci.platform.common.domain.git.event.MergeRequestState;
import org.febit.libci.platform.common.domain.git.event.PushEvent;
import org.febit.libci.platform.common.domain.git.event.Ref;
import org.febit.libci.platform.common.domain.git.event.TagEvent;
import org.febit.libci.platform.common.git.GitRefs;
import org.febit.libci.platform.common.git.GitRepoPaths;
import org.febit.libci.platform.common.git.GitShas;
import org.febit.libci.platform.common.util.LimitedInputStream;
import org.febit.libci.platform.webhook.WebhookErrors;
import org.febit.libci.platform.webhook.model.GitEventOutcome;
import org.febit.libci.platform.webhook.model.GitEventStage;
import org.febit.libci.platform.webhook.model.GitWebhookSubscription;
import org.febit.libci.platform.webhook.model.RepoBinding;
import org.febit.libci.platform.webhook.model.gitea.GiteaCommitStatusEvent;
import org.febit.libci.platform.webhook.model.gitea.GiteaEvent;
import org.febit.libci.platform.webhook.model.gitea.GiteaEventKind;
import org.febit.libci.platform.webhook.model.gitea.GiteaForkEvent;
import org.febit.libci.platform.webhook.model.gitea.GiteaIssueCommentEvent;
import org.febit.libci.platform.webhook.model.gitea.GiteaIssueEvent;
import org.febit.libci.platform.webhook.model.gitea.GiteaPackageEvent;
import org.febit.libci.platform.webhook.model.gitea.GiteaPullRequestEvent;
import org.febit.libci.platform.webhook.model.gitea.GiteaReleaseEvent;
import org.febit.libci.platform.webhook.model.gitea.GiteaRepoCreateEvent;
import org.febit.libci.platform.webhook.model.gitea.GiteaRepoDeleteEvent;
import org.febit.libci.platform.webhook.model.gitea.GiteaRepoPushEvent;
import org.febit.libci.platform.webhook.model.gitea.GiteaRepositoryEvent;
import org.febit.libci.platform.webhook.model.gitea.GiteaWebhookDelivery;
import org.febit.libci.platform.webhook.model.gitea.GiteaWikiEvent;
import org.febit.libci.platform.webhook.model.gitea.GiteaWorkflowJobEvent;
import org.febit.libci.platform.webhook.model.gitea.GiteaWorkflowRunEvent;
import org.febit.libci.platform.webhook.repository.GitRepoRepo;

import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class GiteaWebhookEventBuilder {

    private final Validator validator;
    private final GitRepoRepo repoRepo;

    sealed interface StageResult<T> permits StageResult.Pass, StageResult.End {

        static <T> StageResult<T> pass(T product) {
            return new Pass<>(product);
        }

        static <T> StageResult<T> end(GitEventOutcome outcome) {
            return new End<>(outcome);
        }

        record Pass<T>(T product) implements StageResult<T> {
        }

        record End<T>(GitEventOutcome outcome) implements StageResult<T> {
        }
    }

    private static <T> T productOf(StageResult<T> result) {
        if (result instanceof StageResult.Pass<T>(var product)) {
            return product;
        }
        throw new IllegalStateException("stage ended without a product");
    }

    private static @Nullable GitEvent noTranslation(EventSource source) {
        log.debug(
                "[Webhook] no translation for webhookId={} type={}",
                source.subscription().webhookId(), source.payload().eventKind()
        );
        return null;
    }

    private static boolean payloadTooLarge(JacksonException e) {
        for (Throwable cause = e; cause != null; cause = cause.getCause()) {
            if (cause instanceof LimitedInputStream.PayloadTooLargeException) {
                return true;
            }
        }
        return false;
    }

    public GitEventOutcome build(GiteaWebhookDelivery delivery) {
        var subscription = delivery.subscription();

        var parsed = parse(delivery);
        if (parsed instanceof StageResult.End(var outcome)) {
            return outcome;
        }
        var payload = productOf(parsed);

        var binding = bind(subscription, payload);
        if (binding instanceof StageResult.End(var outcome)) {
            return outcome;
        }
        var repo = productOf(binding);

        var source = new EventSource(delivery.id(), subscription, repo, payload);
        var translation = translate(source);
        if (translation instanceof StageResult.End(var outcome)) {
            return outcome;
        }
        return finish(subscription, productOf(translation));
    }

    /**
     * Stage 1: turns the already bounded body into a validated payload. Shape failures end here.
     */
    StageResult<GiteaEvent> parse(GiteaWebhookDelivery request) {
        var webhookId = request.subscription().webhookId();
        var kind = GiteaEventKind.from(request.eventType());
        switch (kind) {
            case PING -> {
                log.info("[Webhook] ping received webhookId={}", webhookId);
                return StageResult.end(GitEventOutcome.ignored(
                        "unsupported or ping event: " + request.eventType()));
            }
            case UNKNOWN -> {
                log.warn(
                        "[Webhook] ignore unsupported event type webhookId={} type={}",
                        webhookId, request.eventType()
                );
                return StageResult.end(GitEventOutcome.ignored(
                        "unsupported or ping event: " + request.eventType()));
            }
            case PUSH, CREATE, DELETE, PULL_REQUEST, RELEASE, STATUS, WORKFLOW_RUN, WORKFLOW_JOB,
                 FORK, REPOSITORY, ISSUES, ISSUE_COMMENT, WIKI, PACKAGE -> {
            }
        }

        GiteaEvent parsed;
        try {
            parsed = (GiteaEvent) JacksonUtils.parse(
                    new InputStreamReader(request.content(), StandardCharsets.UTF_8),
                    kind.payloadType()
            );
        } catch (JacksonException e) {
            if (payloadTooLarge(e)) {
                log.debug("[Webhook] payload too large webhookId={} type={}", webhookId, request.eventType());
                return StageResult.end(GitEventOutcome.payloadTooLarge());
            }
            // A malformed body must end the delivery with a recorded outcome, not escape as a server error.
            log.debug("[Webhook] invalid payload json webhookId={} type={}", webhookId, request.eventType(), e);
            return StageResult.end(GitEventOutcome.invalidPayloadJson(request.eventType()));
        }
        if (parsed == null) {
            log.debug("[Webhook] invalid payload json webhookId={} type={}", webhookId, request.eventType());
            return StageResult.end(GitEventOutcome.invalidPayloadJson(request.eventType()));
        }

        var rejection = rejectionOf(webhookId, parsed);
        if (rejection != null) {
            return StageResult.end(rejection);
        }
        return StageResult.pass(parsed);
    }

    /**
     * Stage 2: proves the payload was sent for the repository this subscription is bound to.
     */
    StageResult<RepoBinding> bind(GitWebhookSubscription subscription, GiteaEvent payload) {
        var repo = repoRepo.findBindingById(subscription.repoId());
        if (repo == null) {
            log.warn(
                    "[Webhook] repo not found, drop delivery webhookId={} repo={}",
                    subscription.webhookId(), subscription.repoId()
            );
            return StageResult.end(GitEventOutcome.ignored(
                    "repo not found: " + subscription.repoId()));
        }

        var payloadPath = payload.repository().fullName();
        if (!GitRepoPaths.isSame(repo.path(), payloadPath)) {
            log.debug(
                    "[Webhook] repo bound mismatch webhookId={} bound={} payload={}",
                    subscription.webhookId(), repo.path(), payloadPath
            );
            return StageResult.end(GitEventOutcome.rejected(
                    GitEventStage.BIND, WebhookErrors.WEBHOOK_BOUND_MISMATCH,
                    "token bound to {0} is not valid for {1}", repo.path(), payloadPath
            ));
        }

        if (!repo.kind().isGitea()) {
            log.warn(
                    "[Webhook] repo {} is not on a Gitea instance (kind={}), drop delivery",
                    repo.id(), repo.kind()
            );
            return StageResult.end(GitEventOutcome.ignored(
                    "Webhook repository is not hosted on a supported Git service"));
        }
        return StageResult.pass(repo);
    }

    /**
     * Stage 3: maps the payload to the platform event, or drops the delivery when there is nothing to trigger.
     */
    StageResult<GitEvent> translate(EventSource source) {
        var event = switch (source.payload()) {
            case GiteaRepoPushEvent e -> adaptPush(source, e);
            case GiteaPullRequestEvent e -> adaptPullRequest(source, e);
            case GiteaRepoCreateEvent e -> adaptRefCreated(source, e);
            case GiteaRepoDeleteEvent e -> adaptRefDeleted(source, e);
            case GiteaCommitStatusEvent _, GiteaForkEvent _, GiteaIssueCommentEvent _, GiteaIssueEvent _,
                 GiteaPackageEvent _, GiteaReleaseEvent _, GiteaRepositoryEvent _, GiteaWikiEvent _,
                 GiteaWorkflowJobEvent _, GiteaWorkflowRunEvent _ -> noTranslation(source);
        };
        if (event == null) {
            return StageResult.end(GitEventOutcome.ignored("no event: " + source.payload().eventKind().value()));
        }
        return StageResult.pass(event);
    }

    /**
     * Stage 4: the only stage that ends an accepted delivery. A disabled subscription still owns its event, so the
     * enabled flag is a outcome here rather than an admission check.
     */
    private GitEventOutcome finish(GitWebhookSubscription subscription, GitEvent event) {
        if (!subscription.enabled()) {
            log.info("[Webhook] webhook disabled, ignore delivery webhookId={}", subscription.webhookId());
            return GitEventOutcome.disabled(event);
        }
        log.debug(
                "[Webhook] delivery accepted webhookId={} action={} ref={}",
                subscription.webhookId(), event.kind(), event.ref()
        );
        return GitEventOutcome.accepted(event);
    }

    private @Nullable GitEventOutcome rejectionOf(long webhookId, GiteaEvent event) {
        var violations = validator.validate(event);
        if (violations.isEmpty()) {
            return null;
        }
        var detail = violations.stream()
                .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                .collect(Collectors.joining("; "));
        log.warn(
                "[Webhook] payload validation failed webhookId={} type={} detail={}",
                webhookId, event.getClass().getSimpleName(), detail
        );
        return GitEventOutcome.rejected(
                GitEventStage.PARSE, WebhookErrors.WEBHOOK_PAYLOAD_INVALID,
                "Payload contains invalid fields"
        );
    }

    private @Nullable GitEvent adaptPush(EventSource s, GiteaRepoPushEvent e) {
        var kind = e.toEventKind();
        var afterDeleted = GitShas.isZero(e.after());
        if (afterDeleted) {
            if (GitShas.isZero(e.before())) {
                log.info(
                        "[Webhook] ignore no-op push repo={} ref={}, all-zero before/after",
                        s.repo().id(), e.ref()
                );
                return null;
            }
            if (kind == GitEventKind.PUSH) {
                log.debug(
                        "[Webhook] push deletes branch repo={} ref={}, nothing to build",
                        s.repo().id(), e.ref()
                );
            }
        }
        var context = contextOf(s, kind, e.ref());
        if (kind != GitEventKind.PUSH) {
            var headCommitAbsent = kind == GitEventKind.TAG_REMOVED || e.headCommit() == null;
            return TagEvent.builder()
                    .context(context)
                    .tag(new Ref(e.ref(), kind == GitEventKind.TAG_REMOVED ? null : e.after()))
                    .headCommit(headCommitAbsent ? null : e.headCommit().toCommit())
                    .build();
        }
        return PushEvent.builder()
                .context(context)
                .branch(new Ref(e.ref(), afterDeleted ? null : e.after()))
                .before(GitShas.isZero(e.before()) ? null : e.before())
                .forced(Boolean.TRUE.equals(e.forced()))
                .totalCommits(e.totalCommits())
                .headCommit(e.headCommit() == null ? null : e.headCommit().toCommit())
                .build();
    }

    private @Nullable GitEvent adaptRefCreated(EventSource s, GiteaRepoCreateEvent e) {
        if (!e.isTagRef()) {
            log.debug(
                    "[Webhook] no event for create webhookId={} repo={} ref_type={}",
                    s.subscription().webhookId(), s.repo().id(), e.refType()
            );
            return null;
        }
        var tag = new Ref(GitRefs.fullTagRef(e.ref()), e.sha());
        return TagEvent.builder()
                .context(contextOf(s, GitEventKind.TAG_CREATED, tag.ref()))
                .tag(tag)
                .build();
    }

    private @Nullable GitEvent adaptRefDeleted(EventSource s, GiteaRepoDeleteEvent e) {
        if (e.isTagRef()) {
            var tag = new Ref(GitRefs.fullTagRef(e.ref()), null);
            return TagEvent.builder()
                    .context(contextOf(s, GitEventKind.TAG_REMOVED, tag.ref()))
                    .tag(tag)
                    .build();
        }
        if (!e.isBranchRef()) {
            log.debug(
                    "[Webhook] no event for delete webhookId={} repo={} ref_type={}",
                    s.subscription().webhookId(), s.repo().id(), e.refType()
            );
            return null;
        }
        var branch = new Ref(GitRefs.fullBranchRef(e.ref()), null);
        return PushEvent.builder()
                .context(contextOf(s, GitEventKind.PUSH, branch.ref()))
                .branch(branch)
                .forced(false)
                .totalCommits(0)
                .build();
    }

    private @Nullable GitEvent adaptPullRequest(EventSource s, GiteaPullRequestEvent e) {
        var pr = e.pullRequest();
        var kind = e.action().toEventKind(pr);
        if (kind == null) {
            log.debug(
                    "[Webhook] no event for pull_request webhookId={} repo={} action={}",
                    s.subscription().webhookId(), s.repo().id(), e.action()
            );
            return null;
        }
        var targetRef = GitRefs.fullBranchRef(pr.base().ref());
        var state = pr.toMergeRequestState();
        return MergeRequestEvent.builder()
                .context(contextOf(s, kind, targetRef))
                .id(pr.id())
                .iid(pr.number())
                .title(pr.title())
                .body(pr.body())
                .state(state)
                .draft(pr.draft())
                .target(new Ref(targetRef, pr.base().sha()))
                .source(new Ref(GitRefs.fullBranchRef(pr.head().ref()), pr.head().sha()))
                .mergeCommitSha(state == MergeRequestState.MERGED ? pr.mergeCommitSha() : null)
                .webUrl(pr.htmlUrl())
                .createdAt(pr.createdAt())
                .updatedAt(pr.updatedAt())
                .mergedAt(pr.mergedAt())
                .build();
    }

    private EventContext contextOf(EventSource s, GitEventKind kind, String ref) {
        var payload = s.payload();
        var protectedRef = repoRepo.isProtectedRef(s.repo().id(), ref);
        return EventContext.builder()
                .traceId(EventContext.traceId(s.deliveryId(), kind))
                .deliveryId(s.deliveryId())
                .originalKind(payload.eventKind().value())
                .version(EventContext.V1)
                .provider(s.repo().kind())
                .repository(payload.repository().toRepository(s.repo().id()))
                .webhookId(s.subscription().webhookId())
                .projectId(s.subscription().projectId())
                .sender(payload.sender().toActor())
                .action(kind)
                .protectedContext(EventContext.protectedContextOf(kind, protectedRef))
                .build();
    }

    record EventSource(
            String deliveryId,
            GitWebhookSubscription subscription,
            RepoBinding repo,
            GiteaEvent payload
    ) {
    }
}
