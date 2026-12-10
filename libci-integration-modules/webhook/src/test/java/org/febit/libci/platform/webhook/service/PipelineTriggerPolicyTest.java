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

import org.febit.libci.platform.common.domain.ci.ProtectedRef;
import org.febit.libci.platform.common.domain.git.GitInstanceKind;
import org.febit.libci.platform.common.domain.git.event.CommandEvent;
import org.febit.libci.platform.common.domain.git.event.EventActor;
import org.febit.libci.platform.common.domain.git.event.EventContext;
import org.febit.libci.platform.common.domain.git.event.GitEventDecision;
import org.febit.libci.platform.common.domain.git.event.GitEventKind;
import org.febit.libci.platform.common.domain.git.event.PushEvent;
import org.febit.libci.platform.common.domain.git.event.Ref;
import org.febit.libci.platform.common.domain.git.event.Repository;
import org.febit.libci.platform.jmodel.po.GitWebhookPO;
import org.febit.libci.platform.webhook.repository.GitWebhookRepo;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PipelineTriggerPolicyTest {

    private static final long WEBHOOK_ID = 61L;
    private static final Long REPO_ID = 9101L;
    private static final String SHA = "0123456789abcdef0123456789abcdef01234567";

    @Mock
    private GitWebhookRepo repo;

    @InjectMocks
    private PipelineTriggerPolicy policy;

    private static PushEvent push(@Nullable String commitSha, GitEventKind action) {
        var context = EventContext.builder()
                .traceId(UUID.fromString("11111111-2222-3333-4444-555555555555"))
                .originalKind("push")
                .version(EventContext.V1)
                .provider(GitInstanceKind.GITEA_CE)
                .repository(Repository.builder().id(REPO_ID).fullPath("acme/demo").build())
                .webhookId(WEBHOOK_ID)
                .sender(EventActor.builder().login("alice").build())
                .action(action)
                .protectedContext(false)
                .build();
        return PushEvent.builder()
                .context(context)
                .branch(new Ref("refs/heads/main", commitSha))
                .totalCommits(1)
                .build();
    }

    private static PushEvent push() {
        return push(SHA, GitEventKind.PUSH);
    }

    private static CommandEvent command() {
        return command(GitInstanceKind.GITEA_CE);
    }

    private static CommandEvent command(GitInstanceKind provider) {
        var context = EventContext.builder()
                .traceId(UUID.fromString("11111111-2222-3333-4444-555555555555"))
                .version(EventContext.V1)
                .provider(provider)
                .repository(Repository.builder().id(REPO_ID).fullPath("acme/demo").build())
                .webhookId(WEBHOOK_ID)
                .sender(EventActor.builder().login("alice").build())
                .action(GitEventKind.COMMAND)
                .protectedContext(false)
                .build();
        return CommandEvent.builder()
                .context(context)
                .source(new Ref("refs/heads/feature", SHA))
                .build();
    }

    private static GitWebhookPO webhook(List<GitEventKind> events, @Nullable List<ProtectedRef> includes) {
        var po = new GitWebhookPO();
        po.setId(WEBHOOK_ID);
        po.setEvents(events);
        po.setRefsInclude(includes);
        return po;
    }

    private static ProtectedRef antRule(String pattern) {
        var ref = new ProtectedRef();
        ref.setPattern(pattern);
        ref.setMatchType(ProtectedRef.MatchType.ANT);
        return ref;
    }

    private static ProtectedRef regexRule(String pattern) {
        var ref = new ProtectedRef();
        ref.setPattern(pattern);
        ref.setMatchType(ProtectedRef.MatchType.REGEX);
        return ref;
    }

    @Test
    void decide_ignoresActionsThatCannotTrigger() {
        assertThat(policy.decide(push(SHA, GitEventKind.TAG_REMOVED)))
                .isEqualTo(GitEventDecision.IGNORED);
        verifyNoInteractions(repo);
    }

    @Test
    void decide_ignoresEventsWithoutCommitSha() {
        assertThat(policy.decide(push(null, GitEventKind.PUSH)))
                .isEqualTo(GitEventDecision.IGNORED);
        verifyNoInteractions(repo);
    }

    @Test
    void decide_ignoresCommandUntilAuthorizationIsInPlace() {
        assertThat(policy.decide(command())).isEqualTo(GitEventDecision.IGNORED);
        verifyNoInteractions(repo);
    }

    @Test
    void decide_ignoresGitlabCommandAsWell() {
        assertThat(policy.decide(command(GitInstanceKind.GITLAB_CE))).isEqualTo(GitEventDecision.IGNORED);
        verifyNoInteractions(repo);
    }

    @Test
    void decide_filtersWhenWebhookIsGone() {
        when(repo.findById(WEBHOOK_ID)).thenReturn(null);

        assertThat(policy.decide(push())).isEqualTo(GitEventDecision.FILTERED);
    }

    @Test
    void decide_filtersWhenWebhookHasNoEvents() {
        when(repo.findById(WEBHOOK_ID)).thenReturn(webhook(List.of(), null));

        assertThat(policy.decide(push())).isEqualTo(GitEventDecision.FILTERED);
    }

    @Test
    void decide_filtersWhenActionIsNotSubscribed() {
        when(repo.findById(WEBHOOK_ID)).thenReturn(webhook(List.of(GitEventKind.TAG_CREATED), null));

        assertThat(policy.decide(push())).isEqualTo(GitEventDecision.FILTERED);
    }

    @Test
    void decide_filtersWhenRefIsOutsideIncludes() {
        when(repo.findById(WEBHOOK_ID))
                .thenReturn(webhook(List.of(GitEventKind.PUSH), List.of(antRule("refs/heads/release/**"))));

        assertThat(policy.decide(push())).isEqualTo(GitEventDecision.FILTERED);
    }

    @Test
    void decide_filtersWhenRefIsExcluded() {
        var po = webhook(List.of(GitEventKind.PUSH), List.of(antRule("refs/heads/**")));
        po.setRefsExclude(List.of(antRule("refs/heads/m*")));
        when(repo.findById(WEBHOOK_ID)).thenReturn(po);

        assertThat(policy.decide(push())).isEqualTo(GitEventDecision.FILTERED);
    }

    @Test
    void decide_filtersWhenRefRuleHasInvalidRegex() {
        when(repo.findById(WEBHOOK_ID))
                .thenReturn(webhook(List.of(GitEventKind.PUSH), List.of(regexRule("["))));

        assertThat(policy.decide(push())).isEqualTo(GitEventDecision.FILTERED);
    }

    @Test
    void decide_acceptsMatchingEvent() {
        when(repo.findById(WEBHOOK_ID))
                .thenReturn(webhook(List.of(GitEventKind.PUSH), List.of(antRule("refs/heads/**"))));

        assertThat(policy.decide(push())).isEqualTo(GitEventDecision.OK);
    }
}
