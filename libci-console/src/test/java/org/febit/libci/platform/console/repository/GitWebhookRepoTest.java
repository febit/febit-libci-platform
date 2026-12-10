/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.febit.lang.protocol.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.activity.Activities;
import org.febit.libci.platform.common.auth.AuthTokenCodec;
import org.febit.libci.platform.common.auth.GitWebhookTokenGenerator;
import org.febit.libci.platform.common.credential.IssuedCredentialRegistry;
import org.febit.libci.platform.common.domain.activity.ProjectActivityEvent;
import org.febit.libci.platform.common.domain.activity.ProjectActivityType;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.GitWebhookToken;
import org.febit.libci.platform.common.domain.git.event.GitEventKind;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialIssuance;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialScope;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialSubjectType;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.console.model.activity.data.GitWebhookDeletedData;
import org.febit.libci.platform.console.model.activity.data.WebhookCreatedData;
import org.febit.libci.platform.console.model.activity.data.WebhookUpdatedData;
import org.febit.libci.platform.console.model.git.GitWebhookCreateForm;
import org.febit.libci.platform.console.model.git.GitWebhookFilter;
import org.febit.libci.platform.console.model.git.GitWebhookUpdateForm;
import org.febit.libci.platform.console.repository.dao.GitRepoDao;
import org.febit.libci.platform.console.repository.dao.GitWebhookDao;
import org.febit.libci.platform.console.support.ArchivedGuard;
import org.febit.libci.platform.jmodel.po.GitWebhookPO;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentCaptor.forClass;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.anyInt;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@code data.repoPath} must come from the repository path snapshot: it is {@code @NonNull}, so leaving it unset throws
 * an NPE on publish.
 */
@ExtendWith(MockitoExtension.class)
class GitWebhookRepoTest {

    private static final String REPO_PATH = "group/backend";

    @Mock
    private GitWebhookDao dao;
    @Mock
    private GitRepoDao repoDao;
    @Mock
    private Activities activities;
    @Mock
    private AppAuth auth;
    @Mock
    private GitWebhookTokenGenerator tokenGenerator;
    @Mock
    private AuthTokenCodec tokenCodec;
    @Mock
    private IssuedCredentialRegistry registry;
    @Mock
    private ArchivedGuard guard;

    @InjectMocks
    private GitWebhookRepo repo;

    private static GitWebhookPO webhook(long id, Long repoId) {
        var po = new GitWebhookPO();
        po.setId(id);
        po.setRepoId(repoId);
        po.setProjectId(7L);
        return po;
    }

    private static SecretString issuedToken(GitWebhookToken issued) {
        var token = issued.token();
        assert token != null;
        return token;
    }

    private ProjectActivityEvent capturePublished() {
        var captor = forClass(ProjectActivityEvent.Builder.class);
        verify(activities).publish(captor.capture());
        return captor.getValue().build();
    }

    @Test
    void requireThrowsWhenTheWebhookIsMissing() {
        when(dao.findById(9L)).thenReturn(null);

        assertThatThrownBy(() -> repo.require(9L)).isInstanceOf(BusinessException.class);
    }

    @Test
    void listAndFindByIdPassThrough() {
        var po = webhook(1L, 9999L);
        when(dao.listAscBy(any(GitWebhookFilter.class))).thenReturn(List.of(po));
        when(dao.findById(1L)).thenReturn(po);

        assertThat(repo.list(new GitWebhookFilter())).containsExactly(po);
        assertThat(repo.findById(1L)).isSameAs(po);
    }

    @Test
    void tokenOfCombinesTheSiteUrlWithTheMintedToken() {
        var po = webhook(1L, 9999L);
        po.setTokenVersion(0);
        when(dao.findById(1L)).thenReturn(po);
        when(tokenGenerator.forWebhook(eq(po.getRepoId()), eq(1L), eq(0), any()))
                .thenReturn(GitWebhookToken.builder()
                        .repoId(po.getRepoId())
                        .token(SecretString.of("tok"))
                        .tokenExpiresAt(Instant.parse("2026-01-01T00:10:00Z"))
                        .build());

        var issued = repo.tokenOf(1L);

        assertThat(issuedToken(issued).reveal()).isEqualTo("tok");
        assertThat(issued.tokenExpiresAt()).isEqualTo(Instant.parse("2026-01-01T00:10:00Z"));
    }

    @Test
    void tokenOfUsesTheStoredTokenVersion() {
        var po = webhook(1L, 9999L);
        po.setTokenVersion(4);
        when(dao.findById(1L)).thenReturn(po);
        when(tokenGenerator.forWebhook(eq(po.getRepoId()), eq(1L), eq(4), any()))
                .thenReturn(GitWebhookToken.builder()
                        .repoId(po.getRepoId())
                        .token(SecretString.of("tok-4"))
                        .tokenExpiresAt(Instant.parse("2026-01-01T00:10:00Z"))
                        .build());

        assertThat(issuedToken(repo.tokenOf(1L)).reveal()).isEqualTo("tok-4");
    }

    @Test
    void updateWritesNameAndMatching() {
        var po = webhook(1L, 9999L);
        when(dao.findById(1L)).thenReturn(po);
        var form = new GitWebhookUpdateForm();
        form.setName("renamed");
        form.setEvents(List.of(GitEventKind.PUSH));
        when(repoDao.findPathById(9999L)).thenReturn(REPO_PATH);

        repo.update(1L, form);
        verify(dao).updateName(eq(1L), eq("renamed"), any());
        verify(dao).updateMatching(eq(1L), eq(List.of(GitEventKind.PUSH)), eq(null), eq(null), any());

        var event = capturePublished();
        assertThat(event.eventType()).isEqualTo(ProjectActivityType.GIT_WEBHOOK_UPDATED);
        assertThat(event.data()).isInstanceOf(WebhookUpdatedData.class);
        assertThat(((WebhookUpdatedData) event.data()).changes()).isEqualTo(form.changedFields());
    }

    @Test
    void disableAllowsArchivedRepo() {
        Long repoId = 9999L;
        when(dao.findById(11L)).thenReturn(webhook(11L, repoId));
        when(dao.updateEnabled(11L, false, auth)).thenReturn(true);
        when(repoDao.findPathById(repoId)).thenReturn(REPO_PATH);

        repo.disable(11L);

        verify(dao).updateEnabled(11L, false, auth);
        verify(guard, never()).requireRepoActive(repoId);
    }

    @Test
    void disableThrowsWhenTheRowDisappeared() {
        when(dao.findById(1L)).thenReturn(webhook(1L, 9999L));
        when(dao.updateEnabled(1L, false, auth)).thenReturn(false);

        assertThatThrownBy(() -> repo.disable(1L))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void createPublishesRepoPathAndSubscribedEvents() {
        Long repoId = 9999L;
        var form = new GitWebhookCreateForm();
        form.setEnabled(true);
        form.setEvents(List.of(GitEventKind.PUSH, GitEventKind.TAG_CREATED));
        when(repoDao.findPathById(repoId)).thenReturn(REPO_PATH);
        when(repoDao.findProjectIdById(repoId)).thenReturn(7L);

        var created = repo.create(repoId, form);

        var event = capturePublished();
        var data = (WebhookCreatedData) event.data();
        assertEquals(7L, created.getProjectId());
        assertEquals(7L, event.projectId());
        assertEquals(REPO_PATH, data.repoPath());
        assertThat(data.eventTypes())
                .containsExactly(GitEventKind.PUSH.getValue(), GitEventKind.TAG_CREATED.getValue());
    }

    @Test
    void createRejectsANameHeldByAnotherWebhook() {
        var form = new GitWebhookCreateForm();
        form.setName("deploy");
        when(dao.existsByRepoIdAndName(9999L, "deploy", null)).thenReturn(true);

        assertThatThrownBy(() -> repo.create(9999L, form)).isInstanceOf(BusinessException.class);

        verify(dao, never()).insert(any(GitWebhookPO.class));
        verifyNoInteractions(activities);
    }

    @Test
    void createSkipsTheNameCheckWhenTheNameIsBlank() {
        var form = new GitWebhookCreateForm();
        form.setName("  ");
        when(repoDao.findPathById(9999L)).thenReturn(REPO_PATH);
        when(repoDao.findProjectIdById(9999L)).thenReturn(7L);

        repo.create(9999L, form);

        verify(dao, never()).existsByRepoIdAndName(any(), any(), any());
    }

    @Test
    void createRejectsARepoWithoutAnOwningProject() {
        when(repoDao.findProjectIdById(9999L)).thenReturn(null);

        assertThatThrownBy(() -> repo.create(9999L, new GitWebhookCreateForm()))
                .isInstanceOf(BusinessException.class);

        verify(dao, never()).insert(any(GitWebhookPO.class));
        verifyNoInteractions(activities);
    }

    @Test
    void updateRejectsANameHeldByAnotherWebhook() {
        when(dao.findById(1L)).thenReturn(webhook(1L, 9999L));
        when(dao.existsByRepoIdAndName(9999L, "taken", 1L)).thenReturn(true);
        var form = new GitWebhookUpdateForm();
        form.setName("taken");

        assertThatThrownBy(() -> repo.update(1L, form)).isInstanceOf(BusinessException.class);

        verify(dao, never()).updateName(any(), any(), any());
    }

    @Test
    void patchEnabledPublishesRepoPath() {
        Long repoId = 9999L;
        when(dao.findById(11L)).thenReturn(webhook(11L, repoId));
        when(dao.updateEnabled(11L, false, auth)).thenReturn(true);
        when(repoDao.findPathById(repoId)).thenReturn(REPO_PATH);

        repo.disable(11L);

        var data = (WebhookUpdatedData) capturePublished().data();
        assertEquals(REPO_PATH, data.repoPath());
        assertThat(data.changes()).containsExactly("enabled");
    }

    @Test
    void deletePublishesRepoPath() {
        Long repoId = 9999L;
        when(dao.findById(12L)).thenReturn(webhook(12L, repoId));
        when(repoDao.findPathById(repoId)).thenReturn(REPO_PATH);

        repo.delete(12L);

        verify(registry).revokeBySubject(IssuedCredentialSubjectType.WEBHOOK, "12");
        var data = (GitWebhookDeletedData) capturePublished().data();
        assertEquals(REPO_PATH, data.repoPath());
    }

    @Test
    void skipsPublishWhenOwningRepoMissing() {
        Long repoId = 9999L;
        var form = new GitWebhookCreateForm();
        form.setEnabled(true);
        when(repoDao.findPathById(repoId)).thenReturn(null);
        when(repoDao.findProjectIdById(repoId)).thenReturn(7L);

        repo.create(repoId, form);

        verify(activities, never()).publish(any());
    }

    @Test
    void rotateTokenRevokesThePreviousGenerationBeforeRegisteringTheNext() {
        Long repoId = 9999L;
        var po = webhook(13L, repoId);
        po.setTokenVersion(4);
        when(dao.findById(13L)).thenReturn(po);
        when(dao.updateTokenVersion(13L)).thenReturn(1);
        when(repoDao.findPathById(repoId)).thenReturn(REPO_PATH);
        when(registry.nextId()).thenReturn(88L);
        when(tokenGenerator.forWebhook(any(), any(), anyInt(), eq(88L))).thenReturn(
                GitWebhookToken.builder()
                        .token(SecretString.of("t")).tokenExpiresAt(Instant.now()).build());

        repo.rotateToken(13L);

        var captor = forClass(IssuedCredentialIssuance.class);
        InOrder order = inOrder(dao, registry);
        order.verify(dao).updateTokenVersion(13L);
        order.verify(registry).revokeBySubject(IssuedCredentialSubjectType.WEBHOOK, "13");
        order.verify(registry).register(eq(88L), captor.capture());
        verify(dao, never()).update(any(GitWebhookPO.class));
        var issuance = captor.getValue();
        assertThat(issuance.subjectType()).isEqualTo(IssuedCredentialSubjectType.WEBHOOK);
        assertThat(issuance.subjectId()).isEqualTo("13");
        assertThat(issuance.scopeType()).isEqualTo(IssuedCredentialScope.GIT_REPO);
        assertThat(issuance.scopeId()).isEqualTo(repoId.toString());
        assertThat(issuance.name()).isEqualTo("webhook-13");
        var event = capturePublished();
        assertThat(event.eventType()).isEqualTo(ProjectActivityType.GIT_WEBHOOK_UPDATED);
        assertThat(event.data()).isInstanceOf(WebhookUpdatedData.class);
        assertThat(((WebhookUpdatedData) event.data()).changes()).containsExactly("token");
    }

    @Test
    void deleteByRepoIdRevokesAndPublishesEverySubscription() {
        var first = webhook(11L, 9101L);
        var second = webhook(12L, 9101L);
        when(dao.listAscBy(any(GitWebhookFilter.class))).thenReturn(List.of(first, second));
        when(repoDao.findPathById(9101L)).thenReturn(REPO_PATH);

        assertEquals(2, repo.deleteByRepoId(9101L));

        var order = inOrder(registry, dao, activities);
        order.verify(registry).revokeBySubject(IssuedCredentialSubjectType.WEBHOOK, "11");
        order.verify(dao).deleteById(11L, auth);
        order.verify(activities).publish(any(ProjectActivityEvent.Builder.class));
        order.verify(registry).revokeBySubject(IssuedCredentialSubjectType.WEBHOOK, "12");
        order.verify(dao).deleteById(12L, auth);
        order.verify(activities).publish(any(ProjectActivityEvent.Builder.class));
        verify(dao, never()).deleteByRepoId(9101L, auth);
    }

    @Test
    void deleteByRepoIdReturnsZeroWithoutSideEffectsWhenThereAreNoSubscriptions() {
        when(dao.listAscBy(any(GitWebhookFilter.class))).thenReturn(List.of());

        assertEquals(0, repo.deleteByRepoId(9101L));

        verify(dao, never()).deleteById(any(), any());
        verifyNoInteractions(registry, activities, repoDao);
    }

    @Test
    void enableWritesEnabledState() {
        when(dao.findById(1L)).thenReturn(webhook(1L, 9999L));
        when(dao.updateEnabled(1L, true, auth)).thenReturn(true);

        repo.enable(1L);

        verify(dao).updateEnabled(1L, true, auth);
    }
}
