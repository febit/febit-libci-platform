/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.gitlab.service;

import org.febit.boot.util.Errors;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.clients.gitlab.GitLabWebhookApi;
import org.febit.libci.platform.clients.gitlab.model.GitLabHook;
import org.febit.libci.platform.clients.gitlab.model.GitLabHookForm;
import org.febit.libci.platform.clients.gitlab.model.GitLabProjectSubject;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.console.config.SiteProps;
import org.febit.libci.platform.console.gitlab.model.GitLabWebhookTargetForm;
import org.febit.libci.platform.console.gitlab.model.GitLabWebhookVO;
import org.febit.libci.platform.console.model.git.GitRepoFilter;
import org.febit.libci.platform.console.model.git.GitWebhookFilter;
import org.febit.libci.platform.console.repository.GitRepoRepo;
import org.febit.libci.platform.console.repository.GitWebhookRepo;
import org.febit.libci.platform.console.service.GitInstanceCache;
import org.febit.libci.platform.console.util.GitLabErrors;
import org.febit.libci.platform.jmodel.po.GitWebhookPO;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Slf4j
@Service
@lombok.RequiredArgsConstructor
public class GitLabWebhookService {

    private static final String WEBHOOK_NAME = "libci-auto";
    private static final int WEBHOOK_SCAN_SIZE = 50;
    private static final int WEBHOOK_SCAN_MAX_PAGES = 20;

    private final GitInstanceCache gitInstanceCache;
    private final GitWebhookRepo gitWebhookRepo;
    private final GitRepoRepo gitRepoRepo;
    private final GitLabWebhookApi webhookApi;
    private final SiteProps siteProps;

    private record WebhookSecret(String url, SecretString token) {
    }

    private static GitLabProjectSubject repoSubject(
            String baseUrl, SecretString token, GitLabWebhookTargetForm form
    ) {
        return GitLabProjectSubject.builder()
                .baseUrl(baseUrl)
                .bearerToken(token)
                .project(form.getProject())
                .build();
    }

    private static GitLabHookForm webhookForm(WebhookSecret secret, String webhookName) {
        return GitLabHookForm.builder()
                .url(secret.url())
                .name(webhookName)
                .token(secret.token())
                .enableSslVerification(true)
                .pushEvents(true)
                .tagPushEvents(true)
                .mergeRequestsEvents(true)
                .noteEvents(true)
                .build();
    }

    private static List<GitLabHook> webhooksOf(@Nullable Page<GitLabHook> page) {
        if (page == null || page.getRows() == null) {
            return List.of();
        }
        return page.getRows();
    }

    private List<GitLabHook> listWebhooks(GitLabProjectSubject subject) {
        var webhooks = new ArrayList<GitLabHook>();
        for (int page = 1; page <= WEBHOOK_SCAN_MAX_PAGES; page++) {
            var response = webhookApi.list(subject, Pagination.of(page, WEBHOOK_SCAN_SIZE));
            GitLabErrors.ofDelegate(response.getStatus()).failedFrom(response, "list webhooks");
            var rows = webhooksOf(response.getData());
            webhooks.addAll(rows);
            if (rows.size() < WEBHOOK_SCAN_SIZE) {
                return webhooks;
            }
        }
        log.info("[GitLab] Webhook scan reached page cap: cap={} collected={}", WEBHOOK_SCAN_MAX_PAGES, webhooks.size());
        return webhooks;
    }

    public List<GitLabWebhookVO> inspect(SecretString gitLabToken, Long projectId, GitLabWebhookTargetForm form) {
        requireWebhook(projectId, form);
        var subject = repoSubject(gitInstanceCache.apiBaseUrl(form.getGitInstanceId()), gitLabToken, form);
        return listWebhooks(subject).stream()
                .map(GitLabWebhookVO::of)
                .toList();
    }

    public void reconcile(Long projectId, SecretString gitLabToken, GitLabWebhookTargetForm form) {
        var webhook = requireWebhook(projectId, form);
        var secret = new WebhookSecret(
                siteProps.gitlabWebhookUrl(),
                Objects.requireNonNull(gitWebhookRepo.tokenOf(webhook.getId()).token(), "webhook token")
        );
        var webhookName = webhookNameOf(webhook);
        var subject = repoSubject(gitInstanceCache.apiBaseUrl(form.getGitInstanceId()), gitLabToken, form);
        var existing = findWebhook(subject, secret.url());
        if (existing == null) {
            var response = webhookApi.create(subject, webhookForm(secret, webhookName));
            GitLabErrors.ofDelegate(response.getStatus()).failedFrom(response, "create webhook");
            return;
        }
        // GitLab never returns the hook token, so an existing hook must be updated to apply the current
        // token version; skipping here would leave deliveries signed with a stale secret.
        var response = webhookApi.update(subject, existing, webhookForm(secret, webhookName));
        GitLabErrors.ofDelegate(response.getStatus()).failedFrom(response, "update webhook");
        log.info(
                "[GitLab] Webhook updated: url={} name={} project={}",
                secret.url(), webhookName, form.getProject()
        );
    }

    private static String webhookNameOf(GitWebhookPO webhook) {
        var name = webhook.getName();
        return name == null || name.isBlank() ? WEBHOOK_NAME : name;
    }

    private GitWebhookPO requireWebhook(Long projectId, GitLabWebhookTargetForm form) {
        var repoFilter = new GitRepoFilter();
        repoFilter.setProjectId(projectId);
        repoFilter.setInstanceId(form.getGitInstanceId());
        repoFilter.setPath(form.getProject());
        var repos = gitRepoRepo.list(repoFilter);
        Errors.BAD_REQUEST.whenFalse(!repos.isEmpty(), "Git repo not found: {0}", form.getProject());

        var webhookFilter = new GitWebhookFilter();
        webhookFilter.setRepoId(repos.getFirst().getId());
        var webhook = gitWebhookRepo.list(webhookFilter).stream()
                .filter(po -> Boolean.TRUE.equals(po.getEnabled()))
                .findFirst()
                .orElse(null);
        Errors.BAD_REQUEST.whenFalse(webhook != null, "No enabled webhook for git repo: {0}", form.getProject());
        assert webhook != null;
        return webhook;
    }

    private @Nullable Long findWebhook(GitLabProjectSubject subject, String inboundUrl) {
        for (var webhook : listWebhooks(subject)) {
            if (inboundUrl.equals(webhook.url()) && webhook.id() != null) {
                return webhook.id();
            }
        }
        return null;
    }
}
