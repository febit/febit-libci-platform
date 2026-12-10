/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.credential.IssuedCredentialRegistry;
import org.febit.libci.platform.common.domain.account.AccountKind;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.git.GitInstanceKind;
import org.febit.libci.platform.common.domain.git.GitInstanceQuickLinkConfig;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialScope;
import org.febit.libci.platform.console.gitea.service.GiteaBotService;
import org.febit.libci.platform.console.model.git.GitInstanceFilter;
import org.febit.libci.platform.console.model.git.GitRepoFilter;
import org.febit.libci.platform.console.model.project.ProjectCreateForm;
import org.febit.libci.platform.console.repository.AccountRepo;
import org.febit.libci.platform.console.repository.GitInstanceRepo;
import org.febit.libci.platform.console.repository.GitRepoRepo;
import org.febit.libci.platform.console.repository.GitWebhookRepo;
import org.febit.libci.platform.console.repository.ProjectMemberRepo;
import org.febit.libci.platform.console.repository.ProjectRepo;
import org.febit.libci.platform.console.repository.RunnerRepo;
import org.febit.libci.platform.jmodel.po.AccountPO;
import org.febit.libci.platform.jmodel.po.GitInstancePO;
import org.febit.libci.platform.jmodel.po.GitRepoPO;
import org.febit.libci.platform.jmodel.po.ProjectMemberPO;
import org.febit.libci.platform.jmodel.po.ProjectPO;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProjectServiceTest {

    private static final long SPACE_ID = 3L;

    @Mock
    private ProjectRepo repo;
    @Mock
    private ProjectMemberRepo memberRepo;
    @Mock
    private GitRepoRepo gitRepoRepo;
    @Mock
    private GitWebhookRepo webhooks;
    @Mock
    private RunnerRepo runnerRepo;
    @Mock
    private AccountRepo accounts;
    @Mock
    private GitInstanceRepo gitInstances;
    @Mock
    private GiteaBotService bots;
    @Mock
    private IssuedCredentialRegistry credentials;
    @Mock
    private AppAuth auth;

    @InjectMocks
    private ProjectService service;

    private static ProjectPO project() {
        var po = new ProjectPO();
        po.setId(11L);
        return po;
    }

    private static GitRepoPO gitRepo(long id) {
        var po = new GitRepoPO();
        po.setId(id);
        return po;
    }

    private static GitInstancePO gitInstance(long id) {
        var bot = new GitInstanceQuickLinkConfig.GiteaBot();
        bot.setUsernamePrefix("libci-");
        bot.setEmailSuffix("@example.com");
        var config = new GitInstanceQuickLinkConfig();
        config.setGiteaBot(bot);
        var po = new GitInstancePO();
        po.setId(id);
        po.setKind(GitInstanceKind.GITEA_CE);
        po.setQuickLinkEnabled(true);
        po.setQuickLinkConfig(config);
        return po;
    }

    @Test
    void createInitializesTheCreatorAndExtraOwnersOnce() {
        var po = project();
        var form = new ProjectCreateForm();
        form.setOwnerSelf(null);
        form.setOwners(List.of(8L, 7L));
        when(auth.sid()).thenReturn(7L);
        when(repo.create(SPACE_ID, form)).thenReturn(po);

        assertThat(service.create(SPACE_ID, form)).isSameAs(po);

        InOrder order = inOrder(repo, memberRepo);
        order.verify(repo).create(SPACE_ID, form);
        order.verify(memberRepo).initOwners(11L, Set.of(7L, 8L));
    }

    @Test
    void createSkipsTheMemberWriteWhenNoOwnerIsRequested() {
        var form = new ProjectCreateForm();
        form.setOwnerSelf(false);
        when(repo.create(SPACE_ID, form)).thenReturn(project());

        service.create(SPACE_ID, form);

        verifyNoInteractions(memberRepo);
    }

    @Test
    void archiveRevokesScopedCredentialsBeforeFlippingTheFlag() {
        var po = project();
        when(repo.require(11L)).thenReturn(po);
        when(gitRepoRepo.list(any(GitRepoFilter.class))).thenReturn(List.of(gitRepo(101L)));
        when(memberRepo.list(11L)).thenReturn(List.of());
        when(gitInstances.list(any(GitInstanceFilter.class))).thenReturn(List.of());

        service.archive(11L);

        var filterCaptor = ArgumentCaptor.forClass(GitRepoFilter.class);
        InOrder order = inOrder(repo, credentials, gitRepoRepo, webhooks);
        order.verify(repo).require(11L);
        order.verify(credentials).revokeByScope(IssuedCredentialScope.PROJECT, "11");
        order.verify(gitRepoRepo).list(filterCaptor.capture());
        order.verify(credentials).revokeByScope(IssuedCredentialScope.GIT_REPO, "101");
        order.verify(webhooks).deleteByRepoId(101L);
        order.verify(repo).patchArchived(11L, true);
        verify(runnerRepo, never()).deregisterByRepoIds(any());
        verify(runnerRepo, never()).deregisterByProject(any());
        assertThat(filterCaptor.getValue().getProjectId()).isEqualTo(11L);
    }

    @Test
    void deleteStopsSubscriptionsAfterRevokingCredentialsAndBeforeTerminating() {
        var po = project();
        when(repo.require(11L)).thenReturn(po);
        when(gitRepoRepo.list(any(GitRepoFilter.class))).thenReturn(List.of(gitRepo(101L), gitRepo(102L)));
        when(memberRepo.list(11L)).thenReturn(List.of());
        when(gitInstances.list(any(GitInstanceFilter.class))).thenReturn(List.of());

        assertThat(service.deleteById(11L)).isSameAs(po);

        var filterCaptor = ArgumentCaptor.forClass(GitRepoFilter.class);
        InOrder order = inOrder(repo, credentials, gitRepoRepo, webhooks, runnerRepo);
        order.verify(repo).require(11L);
        order.verify(credentials).revokeByScope(IssuedCredentialScope.PROJECT, "11");
        order.verify(gitRepoRepo).list(filterCaptor.capture());
        order.verify(credentials).revokeByScope(IssuedCredentialScope.GIT_REPO, "101");
        order.verify(credentials).revokeByScope(IssuedCredentialScope.GIT_REPO, "102");
        order.verify(webhooks).deleteByRepoId(101L);
        order.verify(webhooks).deleteByRepoId(102L);
        order.verify(runnerRepo).deregisterByRepoIds(List.of(101L, 102L));
        order.verify(runnerRepo).deregisterByProject(11L);
        order.verify(repo).deleteById(11L);
        verify(memberRepo, never()).deleteByProject(11L);
        assertThat(filterCaptor.getValue().getProjectId()).isEqualTo(11L);
    }

    @Test
    void archiveBlocksBotMembersAndGitBots() {
        var member = new ProjectMemberPO();
        member.setAccountId(21L);
        var botAccount = new AccountPO();
        botAccount.setId(21L);
        botAccount.setKind(AccountKind.BOT);
        when(repo.require(11L)).thenReturn(project());
        when(gitRepoRepo.list(any(GitRepoFilter.class))).thenReturn(List.of());
        when(memberRepo.list(11L)).thenReturn(List.of(member));
        when(accounts.briefsByIds(List.of(21L))).thenReturn(List.of(botAccount));
        when(gitInstances.list(any(GitInstanceFilter.class))).thenReturn(List.of(gitInstance(31L)));

        service.archive(11L);

        var order = inOrder(accounts, bots, repo);
        order.verify(accounts).block(21L);
        order.verify(bots).revoke(11L, 31L);
        order.verify(repo).patchArchived(11L, true);
    }

    @Test
    void archiveDoesNotBlockNonBotMembers() {
        var member = new ProjectMemberPO();
        member.setAccountId(21L);
        var userAccount = new AccountPO();
        userAccount.setId(21L);
        userAccount.setKind(AccountKind.USER);
        when(repo.require(11L)).thenReturn(project());
        when(gitRepoRepo.list(any(GitRepoFilter.class))).thenReturn(List.of());
        when(memberRepo.list(11L)).thenReturn(List.of(member));
        when(accounts.briefsByIds(List.of(21L))).thenReturn(List.of(userAccount));
        when(gitInstances.list(any(GitInstanceFilter.class))).thenReturn(List.of());

        service.archive(11L);

        verify(accounts).briefsByIds(List.of(21L));
        verify(accounts, never()).block(any());
    }

    @Test
    void archiveSkipsGitBotRevokeWhenQuickLinkDisabled() {
        var instance = gitInstance(31L);
        instance.setQuickLinkEnabled(false);
        when(repo.require(11L)).thenReturn(project());
        when(gitRepoRepo.list(any(GitRepoFilter.class))).thenReturn(List.of());
        when(memberRepo.list(11L)).thenReturn(List.of());
        when(gitInstances.list(any(GitInstanceFilter.class))).thenReturn(List.of(instance));

        service.archive(11L);

        verify(bots, never()).revoke(any(), any());
        verify(repo).patchArchived(11L, true);
    }

    @Test
    void archiveSkipsNonGiteaInstances() {
        var instance = gitInstance(31L);
        instance.setKind(GitInstanceKind.GITLAB_CE);
        when(repo.require(11L)).thenReturn(project());
        when(gitRepoRepo.list(any(GitRepoFilter.class))).thenReturn(List.of());
        when(memberRepo.list(11L)).thenReturn(List.of());
        when(gitInstances.list(any(GitInstanceFilter.class))).thenReturn(List.of(instance));

        service.archive(11L);

        verify(bots, never()).revoke(any(), any());
        verify(repo).patchArchived(11L, true);
    }

    @Test
    void archiveFailsWhenGitBotRevokeFails() {
        when(repo.require(11L)).thenReturn(project());
        when(gitRepoRepo.list(any(GitRepoFilter.class))).thenReturn(List.of());
        when(memberRepo.list(11L)).thenReturn(List.of());
        when(gitInstances.list(any(GitInstanceFilter.class))).thenReturn(List.of(gitInstance(31L)));
        var failure = new RuntimeException("boom");
        doThrow(failure).when(bots).revoke(11L, 31L);

        assertThatThrownBy(() -> service.archive(11L)).isSameAs(failure);

        verify(bots).revoke(11L, 31L);
        verify(repo, never()).patchArchived(any(), anyBoolean());
    }
}
