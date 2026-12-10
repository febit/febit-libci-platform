/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.service;

import org.febit.lang.jackson.JacksonUtils;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;

import org.febit.libci.platform.common.domain.git.event.CommandEvent;
import org.febit.libci.platform.common.domain.git.event.Commit;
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
import org.febit.libci.platform.webhook.model.gitlab.GitLabEvent;
import org.febit.libci.platform.webhook.model.gitlab.GitLabEventCommit;
import org.febit.libci.platform.webhook.model.gitlab.GitLabEventKind;
import org.febit.libci.platform.webhook.model.gitlab.GitLabMergeRequestEvent;
import org.febit.libci.platform.webhook.model.gitlab.GitLabNoteEvent;
import org.febit.libci.platform.webhook.model.gitlab.GitLabPushEvent;
import org.febit.libci.platform.webhook.model.gitlab.GitLabWebhookDelivery;
import org.febit.libci.platform.webhook.repository.GitRepoRepo;

import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class GitLabWebhookEventBuilder {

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
                source.subscription().webhookId(), source.payload().objectKind()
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

    public GitEventOutcome build(GitLabWebhookDelivery delivery) {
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

    StageResult<GitLabEvent> parse(GitLabWebhookDelivery request) {
        var webhookId = request.subscription().webhookId();
        var kind = GitLabEventKind.from(request.eventType());
        if (kind == GitLabEventKind.UNKNOWN) {
            log.warn(
                    "[Webhook] ignore unsupported event type webhookId={} type={}",
                    webhookId, request.eventType()
            );
            return StageResult.end(GitEventOutcome.ignored(
                    "unsupported event: " + request.eventType()));
        }

        GitLabEvent parsed;
        try {
            parsed = (GitLabEvent) JacksonUtils.parse(
                    new InputStreamReader(request.content(), StandardCharsets.UTF_8),
                    kind.payloadType()
            );
        } catch (JacksonException e) {
            if (payloadTooLarge(e)) {
                log.debug("[Webhook] payload too large webhookId={} type={}", webhookId, request.eventType());
                return StageResult.end(GitEventOutcome.payloadTooLarge());
            }
            log.debug("[Webhook] invalid payload json webhookId={} type={}", webhookId, request.eventType(), e);
            return StageResult.end(GitEventOutcome.invalidPayloadJson(request.eventType()));
        }
        if (parsed == null || !kind.objectKind().equals(parsed.objectKind())) {
            log.debug(
                    "[Webhook] object_kind mismatch webhookId={} header={} payload={}",
                    webhookId, request.eventType(), parsed == null ? null : parsed.objectKind()
            );
            return StageResult.end(GitEventOutcome.invalidPayloadJson(request.eventType()));
        }

        var rejection = rejectionOf(webhookId, parsed);
        if (rejection != null) {
            return StageResult.end(rejection);
        }
        return StageResult.pass(parsed);
    }

    StageResult<RepoBinding> bind(GitWebhookSubscription subscription, GitLabEvent payload) {
        var repo = repoRepo.findBindingById(subscription.repoId());
        if (repo == null) {
            log.warn(
                    "[Webhook] repo not found, drop delivery webhookId={} repo={}",
                    subscription.webhookId(), subscription.repoId()
            );
            return StageResult.end(GitEventOutcome.ignored(
                    "repo not found: " + subscription.repoId()));
        }

        var payloadPath = payload.project().pathWithNamespace();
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

        if (!repo.kind().isGitlab()) {
            log.warn(
                    "[Webhook] repo {} is not on a GitLab instance (kind={}), drop delivery",
                    repo.id(), repo.kind()
            );
            return StageResult.end(GitEventOutcome.ignored(
                    "Webhook repository is not hosted on a supported Git service"));
        }
        return StageResult.pass(repo);
    }

    StageResult<GitEvent> translate(EventSource source) {
        var event = switch (source.payload()) {
            case GitLabPushEvent e -> adaptPush(source, e);
            case GitLabMergeRequestEvent e -> adaptMergeRequest(source, e);
            case GitLabNoteEvent e -> adaptNote(source, e);
        };
        if (event == null) {
            return StageResult.end(GitEventOutcome.ignored("no event: " + source.payload().objectKind()));
        }
        return StageResult.pass(event);
    }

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

    private @Nullable GitEventOutcome rejectionOf(long webhookId, GitLabEvent event) {
        var violations = validator.validate(event);
        if (violations.isEmpty()) {
            return null;
        }
        var detail = violations.stream()
                .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                .collect(Collectors.joining("; "));
        log.warn(
                "[Webhook] payload validation failed webhookId={} type={} detail={}",
                webhookId, event.objectKind(), detail
        );
        return GitEventOutcome.rejected(
                GitEventStage.PARSE, WebhookErrors.WEBHOOK_PAYLOAD_INVALID,
                "Payload contains invalid fields"
        );
    }

    private @Nullable GitEvent adaptPush(EventSource s, GitLabPushEvent e) {
        var context = contextOf(s, e.eventKind() == GitLabEventKind.TAG_PUSH
                ? GitEventKind.TAG_CREATED : GitEventKind.PUSH, e.ref());
        var headCommit = lastCommit(e.commits());

        if (e.eventKind() == GitLabEventKind.TAG_PUSH) {
            var removed = GitShas.isZero(e.after()) || GitShas.isZero(e.checkoutSha());
            var kind = removed ? GitEventKind.TAG_REMOVED : GitEventKind.TAG_CREATED;
            var sha = removed ? null : (e.checkoutSha() != null ? e.checkoutSha() : e.after());
            return TagEvent.builder()
                    .context(contextOf(s, kind, e.ref()))
                    .tag(new Ref(e.ref(), sha))
                    .headCommit(removed ? null : headCommit)
                    .build();
        }

        var afterDeleted = GitShas.isZero(e.after());
        if (afterDeleted && GitShas.isZero(e.before())) {
            log.info(
                    "[Webhook] ignore no-op push repo={} ref={}, all-zero before/after",
                    s.repo().id(), e.ref()
            );
            return null;
        }
        return PushEvent.builder()
                .context(context)
                .branch(new Ref(e.ref(), afterDeleted ? null : e.after()))
                .before(GitShas.isZero(e.before()) ? null : e.before())
                .forced(false)
                .totalCommits(e.totalCommitsCount() == null ? 0 : e.totalCommitsCount())
                .headCommit(afterDeleted ? null : headCommit)
                .build();
    }

    private @Nullable Commit lastCommit(@Nullable List<GitLabEventCommit> commits) {
        if (commits == null || commits.isEmpty()) {
            return null;
        }
        return commits.get(commits.size() - 1).toCommit();
    }

    private @Nullable GitEvent adaptMergeRequest(EventSource s, GitLabMergeRequestEvent e) {
        var attrs = e.objectAttributes();
        var kind = attrs.toEventKind();
        if (kind == null) {
            log.debug(
                    "[Webhook] no event for merge_request webhookId={} repo={} action={}",
                    s.subscription().webhookId(), s.repo().id(), attrs.action()
            );
            return null;
        }
        var targetRef = GitRefs.fullBranchRef(attrs.targetBranch());
        var sourceRef = GitRefs.fullBranchRef(attrs.sourceBranch());
        var state = attrs.toMergeRequestState();
        return MergeRequestEvent.builder()
                .context(contextOf(s, kind, targetRef))
                .id(attrs.id())
                .iid(attrs.iid())
                .title(attrs.title())
                .body(attrs.description())
                .state(state)
                .draft(attrs.isDraft())
                .target(new Ref(targetRef, null))
                .source(new Ref(sourceRef, attrs.lastCommit() == null ? null : attrs.lastCommit().id()))
                .mergeCommitSha(state == MergeRequestState.MERGED ? attrs.mergeCommitSha() : null)
                .webUrl(attrs.url())
                .createdAt(attrs.createdAt())
                .updatedAt(attrs.updatedAt())
                .mergedAt(attrs.mergedAt())
                .build();
    }

    private @Nullable GitEvent adaptNote(EventSource s, GitLabNoteEvent e) {
        var attrs = e.objectAttributes();
        if (!attrs.isRetestOnMergeRequest()) {
            log.debug(
                    "[Webhook] no event for note webhookId={} repo={} noteable={}",
                    s.subscription().webhookId(), s.repo().id(), attrs.noteableType()
            );
            return null;
        }
        var mr = e.mergeRequest();
        if (mr == null || mr.lastCommit() == null) {
            log.debug(
                    "[Webhook] /retest without merge request head, drop webhookId={} repo={}",
                    s.subscription().webhookId(), s.repo().id()
            );
            return null;
        }
        var sourceRef = GitRefs.fullBranchRef(mr.sourceBranch());
        return CommandEvent.builder()
                .context(contextOf(s, GitEventKind.COMMAND, sourceRef))
                .source(new Ref(sourceRef, mr.lastCommit().id()))
                .build();
    }

    private EventContext contextOf(EventSource s, GitEventKind kind, String ref) {
        var payload = s.payload();
        var protectedRef = repoRepo.isProtectedRef(s.repo().id(), ref);
        return EventContext.builder()
                .traceId(EventContext.traceId(s.deliveryId(), kind))
                .deliveryId(s.deliveryId())
                .originalKind(payload.objectKind())
                .version(EventContext.V1)
                .provider(s.repo().kind())
                .repository(payload.project().toRepository(s.repo().id()))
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
            GitLabEvent payload
    ) {
    }
}
