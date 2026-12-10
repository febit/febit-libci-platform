/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.febit.boot.util.Errors;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import org.febit.libci.platform.common.activity.Activities;
import org.febit.libci.platform.common.auth.AuthTokenCodec;
import org.febit.libci.platform.common.auth.GitWebhookTokenGenerator;
import org.febit.libci.platform.common.credential.IssuedCredentialRegistry;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.GitWebhookToken;
import org.febit.libci.platform.common.domain.ci.ProtectedRef;
import org.febit.libci.platform.common.domain.git.event.GitEventKind;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialIssuance;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialScope;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialSubjectType;
import org.febit.libci.platform.common.domain.operation.ObjectRef;
import org.febit.libci.platform.console.model.activity.data.GitWebhookDeletedData;
import org.febit.libci.platform.console.model.activity.data.WebhookCreatedData;
import org.febit.libci.platform.console.model.activity.data.WebhookUpdatedData;
import org.febit.libci.platform.console.model.git.*;
import org.febit.libci.platform.console.repository.dao.GitRepoDao;
import org.febit.libci.platform.console.repository.dao.GitWebhookDao;
import org.febit.libci.platform.console.support.ArchivedGuard;
import org.febit.libci.platform.console.util.ConsoleErrors;
import org.febit.libci.platform.jmodel.po.GitWebhookPO;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static org.febit.lang.util.Defaults.nvl;

@Slf4j
@Repository
@lombok.RequiredArgsConstructor
public class GitWebhookRepo {

    private static final List<GitEventKind> DEFAULT_EVENTS = List.of(
            GitEventKind.PUSH,
            GitEventKind.TAG_CREATED,
            GitEventKind.MERGE_REQUEST_OPENED,
            GitEventKind.MERGE_REQUEST_UPDATED,
            GitEventKind.MERGE_REQUEST_MERGED
    );

    private final AppAuth auth;
    private final GitWebhookDao dao;
    private final GitRepoDao repoDao;
    private final ArchivedGuard guard;

    private final Activities activities;
    private final GitWebhookTokenGenerator webhookTokenGenerator;
    private final AuthTokenCodec tokenCodec;

    private final IssuedCredentialRegistry registry;

    @Nullable
    public Long findProjectIdById(Long id) {
        return dao.findProjectIdById(id);
    }

    public GitWebhookPO require(Long id) {
        var po = dao.findById(id);
        Errors.NOT_FOUND.whenNull(po, "Webhook not found: {0}", id);
        assert po != null;
        return po;
    }

    public List<GitWebhookPO> list(GitWebhookFilter filter) {
        return dao.listAscBy(filter);
    }

    public Page<GitWebhookPO> search(Pagination page, GitWebhookAdminFilter filter) {
        return dao.page(page, filter);
    }

    @Nullable
    public GitWebhookPO findById(Long id) {
        return dao.findById(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public GitWebhookToken tokenOf(Long id) {
        var po = require(id);
        var tokenVersion = po.getTokenVersion();
        var credentialId = registry.nextId();
        var token = webhookTokenGenerator.forWebhook(po.getRepoId(), po.getId(), tokenVersion, credentialId);
        registry.register(credentialId, IssuedCredentialIssuance.builder()
                .subjectType(IssuedCredentialSubjectType.WEBHOOK)
                .subjectId(String.valueOf(po.getId()))
                .scopeType(IssuedCredentialScope.GIT_REPO)
                .scopeId(po.getRepoId().toString())
                .name(webhookLabel(po))
                .expiresAt(token.tokenExpiresAt())
                .signingKeyId(tokenCodec.signingKeyIdOf(token.token()))
                .build());
        return token;
    }

    @Transactional(rollbackFor = Exception.class)
    public GitWebhookPO create(Long repoId, GitWebhookCreateForm form) {
        guard.requireRepoActive(repoId);
        ProtectedRef.validate("refsInclude", form.getRefsInclude());
        ProtectedRef.validate("refsExclude", form.getRefsExclude());
        var name = form.getName() == null || form.getName().isBlank() ? null : form.getName();
        assertNameAbsent(repoId, name, null);
        var projectId = repoDao.findProjectIdById(repoId);
        Errors.NOT_FOUND.whenNull(projectId, "Project for repo not found: {0}", repoId);
        assert projectId != null;
        var created = new GitWebhookPO();
        created.setRepoId(repoId);
        created.setProjectId(projectId);
        created.setName(name);
        created.setEnabled(Boolean.TRUE.equals(form.getEnabled()));
        created.setEvents(nvl(form.getEvents(), DEFAULT_EVENTS));
        created.setRefsInclude(nvl(form.getRefsInclude(), List.of()));
        created.setRefsExclude(nvl(form.getRefsExclude(), List.of()));
        created.setTokenVersion(0);
        created.created(auth);
        dao.insert(created);
        log.info("[Webhook] created repo={} webhookId={} name={}", repoId, created.getId(), created.getName());
        publishCreated(created);
        return created;
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, GitWebhookUpdateForm form) {
        ProtectedRef.validate("refsInclude", form.getRefsInclude());
        ProtectedRef.validate("refsExclude", form.getRefsExclude());
        var po = require(id);
        guard.requireRepoActive(po.getRepoId());
        assertNameAbsent(po.getRepoId(), form.getName(), id);
        dao.updateName(id, form.getName(), auth);
        dao.updateMatching(id, form.getEvents(), form.getRefsInclude(), form.getRefsExclude(), auth);
        publishUpdated(po, form);
    }

    @Transactional(rollbackFor = Exception.class)
    public void enable(Long id) {
        patchEnabled(id, true);
    }

    @Transactional(rollbackFor = Exception.class)
    public void disable(Long id) {
        patchEnabled(id, false);
    }

    private void patchEnabled(Long id, boolean enabled) {
        var po = require(id);
        if (enabled) {
            guard.requireRepoActive(po.getRepoId());
        }
        var affected = dao.updateEnabled(id, enabled, auth);
        Errors.NOT_FOUND.whenFalse(affected, "Webhook not found: {0}", id);
        publishEnabledChanged(po);
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        var po = require(id);
        guard.requireRepoActive(po.getRepoId());
        registry.revokeBySubject(IssuedCredentialSubjectType.WEBHOOK, String.valueOf(id));
        dao.deleteById(id, auth);
        log.info("[Webhook] deleted webhookId={} repo={}", id, po.getRepoId());
        publishDeleted(po);
    }

    @Transactional(rollbackFor = Exception.class)
    public int deleteByRepoId(Long repoId) {
        var filter = new GitWebhookFilter();
        filter.setRepoId(repoId);
        var subscriptions = list(filter);
        for (var po : subscriptions) {
            registry.revokeBySubject(IssuedCredentialSubjectType.WEBHOOK, String.valueOf(po.getId()));
            dao.deleteById(po.getId(), auth);
            publishDeleted(po);
        }
        if (!subscriptions.isEmpty()) {
            log.info("[Webhook] unlinked repo subscriptions repo={} affected={}", repoId, subscriptions.size());
        }
        return subscriptions.size();
    }

    @Transactional(rollbackFor = Exception.class)
    public GitWebhookToken rotateToken(Long id) {
        var po = require(id);
        guard.requireRepoActive(po.getRepoId());
        var updated = dao.updateTokenVersion(id);
        Errors.NOT_FOUND.whenFalse(updated > 0, "Webhook not found: {0}", id);
        registry.revokeBySubject(IssuedCredentialSubjectType.WEBHOOK, String.valueOf(id));
        publishTokenRotated(po);
        return tokenOf(id);
    }

    private static String webhookLabel(GitWebhookPO po) {
        var name = po.getName();
        return name == null || name.isBlank() ? "webhook-" + po.getId() : name;
    }

    /**
     * A null name means "unnamed", and PostgreSQL keeps NULLs distinct in a unique index, so unnamed webhooks of one
     * repository never collide.
     */
    private void assertNameAbsent(Long repoId, @Nullable String name, @Nullable Long excludeId) {
        if (name == null || name.isBlank()) {
            return;
        }
        ConsoleErrors.CONSOLE_NAME_CONFLICT.whenFalse(
                !dao.existsByRepoIdAndName(repoId, name, excludeId),
                "Webhook name conflict: {0}", name
        );
    }

    private void publishCreated(GitWebhookPO webhook) {
        var repoPath = repoDao.findPathById(webhook.getRepoId());
        if (repoPath == null) {
            return;
        }
        var events = webhook.getEvents();
        var eventTypes = nvl(events, DEFAULT_EVENTS).stream()
                .map(GitEventKind::getValue)
                .toList();
        activities.publish(WebhookCreatedData.builder()
                .repoPath(repoPath)
                .eventTypes(eventTypes)
                .toEvent(webhook.getProjectId(), ObjectRef.of(webhook.getId(), repoPath))
        );
    }

    private void publishUpdated(GitWebhookPO po, GitWebhookUpdateForm form) {
        var repoPath = repoDao.findPathById(po.getRepoId());
        if (repoPath == null) {
            return;
        }
        activities.publish(WebhookUpdatedData.builder()
                .repoPath(repoPath)
                .changes(form.changedFields())
                .toEvent(po.getProjectId(), ObjectRef.of(po.getId(), repoPath))
        );
    }

    private void publishEnabledChanged(GitWebhookPO po) {
        var repoPath = repoDao.findPathById(po.getRepoId());
        if (repoPath == null) {
            return;
        }
        activities.publish(WebhookUpdatedData.builder()
                .repoPath(repoPath)
                .changes(List.of("enabled"))
                .toEvent(po.getProjectId(), ObjectRef.of(po.getId(), repoPath))
        );
    }

    private void publishTokenRotated(GitWebhookPO po) {
        var repoPath = repoDao.findPathById(po.getRepoId());
        if (repoPath == null) {
            return;
        }
        activities.publish(WebhookUpdatedData.builder()
                .repoPath(repoPath)
                .changes(List.of("token"))
                .toEvent(po.getProjectId(), ObjectRef.of(po.getId(), repoPath))
        );
    }

    private void publishDeleted(GitWebhookPO po) {
        var repoPath = repoDao.findPathById(po.getRepoId());
        if (repoPath == null) {
            return;
        }
        activities.publish(GitWebhookDeletedData.builder()
                .repoPath(repoPath)
                .toEvent(po.getProjectId(), ObjectRef.of(po.getId(), repoPath))
        );
    }
}
