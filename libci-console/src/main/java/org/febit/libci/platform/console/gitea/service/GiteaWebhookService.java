/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.gitea.service;

import org.febit.boot.util.Errors;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.clients.gitea.GiteaWebhookApi;
import org.febit.libci.platform.clients.gitea.model.GiteaHook;
import org.febit.libci.platform.clients.gitea.model.GiteaHookCreateForm;
import org.febit.libci.platform.clients.gitea.model.GiteaHookEditForm;
import org.febit.libci.platform.clients.gitea.model.GiteaRepoSubject;
import org.febit.libci.platform.common.domain.auth.GitWebhookToken;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.common.web.HttpAuthScheme;
import org.febit.libci.platform.console.config.SiteProps;
import org.febit.libci.platform.console.gitea.model.GiteaWebhookTargetForm;
import org.febit.libci.platform.console.gitea.model.GiteaWebhookVO;
import org.febit.libci.platform.console.model.git.GitRepoFilter;
import org.febit.libci.platform.console.model.git.GitWebhookFilter;
import org.febit.libci.platform.console.repository.GitRepoRepo;
import org.febit.libci.platform.console.repository.GitWebhookRepo;
import org.febit.libci.platform.console.service.GitInstanceCache;
import org.febit.libci.platform.console.util.GiteaErrors;
import org.febit.libci.platform.jmodel.po.GitWebhookPO;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Slf4j
@Service
@lombok.RequiredArgsConstructor
public class GiteaWebhookService {

    private static final String WEBHOOK_TYPE = "gitea";
    private static final String WEBHOOK_NAME = "libci-auto";

    private static final List<String> WEBHOOK_EVENTS = List.of(
            "push",
            "create",
            "delete",
            "pull_request",
            "pull_request_sync"
    );

    private static final int WEBHOOK_SCAN_SIZE = 50;
    private static final int WEBHOOK_SCAN_MAX_PAGES = 20;

    private final GitInstanceCache gitInstanceCache;
    private final GitWebhookRepo gitWebhookRepo;
    private final GitRepoRepo gitRepoRepo;
    private final GiteaWebhookApi webhookApi;
    private final SiteProps siteProps;

    private record WebhookSecret(String url, GitWebhookToken token) {
    }

    private static SecretString authorizationHeader(WebhookSecret secret) {
        return Objects.requireNonNull(secret.token().token(), "webhook token")
                .prepend(HttpAuthScheme.BEARER_PREFIX);
    }

    private static GiteaHookCreateForm webhookCreateForm(WebhookSecret secret, String webhookName) {
        return GiteaHookCreateForm.builder()
                .active(true)
                .name(webhookName)
                .type(WEBHOOK_TYPE)
                .events(WEBHOOK_EVENTS)
                .authorizationHeader(authorizationHeader(secret))
                .config(webhookConfig(secret))
                .build();
    }

    private static GiteaHookEditForm webhookEditForm(WebhookSecret secret, String webhookName) {
        return GiteaHookEditForm.builder()
                .active(true)
                .name(webhookName)
                .events(WEBHOOK_EVENTS)
                .authorizationHeader(authorizationHeader(secret))
                .config(webhookConfig(secret))
                .build();
    }

    private static Map<String, String> webhookConfig(WebhookSecret secret) {
        return Map.of(
                "url", secret.url(),
                "content_type", "json",
                "http_method", "post"
        );
    }

    private static List<GiteaHook> webhooksOf(@Nullable Page<GiteaHook> page) {
        if (page == null) {
            return List.of();
        }
        var rows = page.getRows();
        if (rows == null) {
            return List.of();
        }
        return rows;
    }

    private static GiteaRepoSubject repoSubject(
            String baseUrl, SecretString token, GiteaWebhookTargetForm form) {
        return GiteaRepoSubject.builder()
                .baseUrl(baseUrl)
                .accessToken(token)
                .owner(form.getOwner())
                .repo(form.getRepo())
                .build();
    }

    private List<GiteaHook> listWebhooks(GiteaRepoSubject subject) {
        var webhooks = new ArrayList<GiteaHook>();
        for (int page = 1; page <= WEBHOOK_SCAN_MAX_PAGES; page++) {
            var response = webhookApi.list(subject, Pagination.of(page, WEBHOOK_SCAN_SIZE));
            GiteaErrors.ofDelegate(response.getStatus()).failedFrom(response, "list webhooks");
            var rows = webhooksOf(response.getData());
            webhooks.addAll(rows);
            if (rows.size() < WEBHOOK_SCAN_SIZE) {
                return webhooks;
            }
        }
        log.info("[Gitea] Webhook scan reached page cap: cap={} collected={}", WEBHOOK_SCAN_MAX_PAGES, webhooks.size());
        return webhooks;
    }

    public List<GiteaWebhookVO> inspect(SecretString giteaToken, Long projectId, GiteaWebhookTargetForm form) {
        requireWebhook(projectId, form);
        var subject = repoSubject(gitInstanceCache.apiBaseUrl(form.getGitInstanceId()), giteaToken, form);
        return listWebhooks(subject).stream()
                .map(GiteaWebhookVO::of)
                .toList();
    }

    public void reconcile(Long projectId, SecretString giteaToken, GiteaWebhookTargetForm form) {
        var webhook = requireWebhook(projectId, form);
        var secret = new WebhookSecret(
                siteProps.webhookUrl(),
                gitWebhookRepo.tokenOf(webhook.getId())
        );
        var webhookName = webhookNameOf(webhook);
        var subject = repoSubject(gitInstanceCache.apiBaseUrl(form.getGitInstanceId()), giteaToken, form);
        var existing = findWebhook(subject, secret.url());
        if (existing == null) {
            var response = webhookApi.create(subject, webhookCreateForm(secret, webhookName));
            GiteaErrors.ofDelegate(response.getStatus()).failedFrom(response, "create webhook");
            return;
        }
        if (isUpToDate(existing, secret, webhookName)) {
            log.info(
                    "[Gitea] Webhook reconcile skipped: already points to url={} owner={} repo={}",
                    secret.url(), form.getOwner(), form.getRepo()
            );
            return;
        }
        // Must patch, not recreate: a new webhook would leave the old one rejecting deliveries with the stale token.
        var response = webhookApi.patch(subject, existing.id(), webhookEditForm(secret, webhookName));
        GiteaErrors.ofDelegate(response.getStatus()).failedFrom(response, "update webhook");
        log.info(
                "[Gitea] Webhook updated: url={} name={} owner={} repo={}",
                secret.url(), webhookName, form.getOwner(), form.getRepo()
        );
    }

    private static String webhookNameOf(GitWebhookPO webhook) {
        var name = webhook.getName();
        return name == null || name.isBlank() ? WEBHOOK_NAME : name;
    }

    private static boolean isUpToDate(ExistingWebhook webhook, WebhookSecret secret, String webhookName) {
        var events = webhook.events();
        var current = webhook.authorizationHeader();
        return current != null
                && authorizationHeader(secret).equals(current)
                && events != null
                && events.containsAll(WEBHOOK_EVENTS)
                && webhookName.equals(webhook.name());
    }

    private GitWebhookPO requireWebhook(Long projectId, GiteaWebhookTargetForm form) {
        var repoFilter = new GitRepoFilter();
        repoFilter.setProjectId(projectId);
        repoFilter.setInstanceId(form.getGitInstanceId());
        repoFilter.setPath(form.getOwner() + "/" + form.getRepo());
        var repos = gitRepoRepo.list(repoFilter);
        Errors.BAD_REQUEST.whenFalse(
                !repos.isEmpty(), "Git repo not found: {0}/{1}", form.getOwner(), form.getRepo());

        var webhookFilter = new GitWebhookFilter();
        webhookFilter.setRepoId(repos.getFirst().getId());
        var webhook = gitWebhookRepo.list(webhookFilter).stream()
                .filter(po -> Boolean.TRUE.equals(po.getEnabled()))
                .findFirst()
                .orElse(null);
        Errors.BAD_REQUEST.whenFalse(
                webhook != null, "No enabled webhook for git repo: {0}/{1}", form.getOwner(), form.getRepo());
        assert webhook != null;
        return webhook;
    }

    private @Nullable ExistingWebhook findWebhook(GiteaRepoSubject subject, String inboundUrl) {
        for (var webhook : listWebhooks(subject)) {
            var config = webhook.config();
            if (config == null) {
                continue;
            }
            if (!inboundUrl.equals(config.get("url"))) {
                continue;
            }
            var id = webhook.id();
            if (id == null) {
                continue;
            }
            return new ExistingWebhook(id, webhook.name(), webhook.authorizationHeader(), webhook.events());
        }
        return null;
    }

    private record ExistingWebhook(
            long id,
            @Nullable String name,
            @Nullable SecretString authorizationHeader,
            @Nullable List<String> events
    ) {
    }
}
