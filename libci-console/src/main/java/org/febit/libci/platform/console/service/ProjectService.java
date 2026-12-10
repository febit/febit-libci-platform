/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.febit.libci.platform.common.credential.IssuedCredentialRegistry;
import org.febit.libci.platform.common.domain.account.AccountKind;
import org.febit.libci.platform.common.domain.auth.AppAuth;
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
import org.febit.libci.platform.jmodel.po.GitInstancePO;
import org.febit.libci.platform.jmodel.po.GitRepoPO;
import org.febit.libci.platform.jmodel.po.ProjectMemberPO;
import org.febit.libci.platform.jmodel.po.ProjectPO;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
@lombok.RequiredArgsConstructor
public class ProjectService {

    private final ProjectRepo repo;
    private final ProjectMemberRepo projectMembers;
    private final GitRepoRepo gitRepoRepo;
    private final GitWebhookRepo webhooks;
    private final RunnerRepo runnerRepo;
    private final AccountRepo accounts;
    private final GitInstanceRepo gitInstances;
    private final GiteaBotService bots;
    private final IssuedCredentialRegistry credentials;
    private final AppAuth auth;

    @Transactional(rollbackFor = Exception.class)
    public ProjectPO create(Long spaceId, ProjectCreateForm form) {
        var po = repo.create(spaceId, form);
        var owners = ownerAccounts(form);
        if (!owners.isEmpty()) {
            projectMembers.initOwners(po.getId(), owners);
        }
        return po;
    }

    @Transactional(rollbackFor = Exception.class)
    public void archive(Long id) {
        var po = repo.require(id);
        revokeProjectIntegrations(po);
        repo.patchArchived(id, true);
    }

    @Transactional(rollbackFor = Exception.class)
    public ProjectPO deleteById(Long id) {
        var po = repo.require(id);
        var repoIds = revokeProjectIntegrations(po);
        runnerRepo.deregisterByRepoIds(repoIds);
        runnerRepo.deregisterByProject(po.getId());
        repo.deleteById(id);
        return po;
    }

    private List<Long> revokeProjectIntegrations(ProjectPO po) {
        var repoIds = revokeScopedCredentials(po);
        repoIds.forEach(webhooks::deleteByRepoId);
        blockAccountsAndBots(po.getId());
        return repoIds;
    }

    private List<Long> revokeScopedCredentials(ProjectPO po) {
        credentials.revokeByScope(IssuedCredentialScope.PROJECT, po.getId().toString());
        var repoFilter = new GitRepoFilter();
        repoFilter.setProjectId(po.getId());
        var repos = gitRepoRepo.list(repoFilter);
        repos.forEach(gitRepo ->
                credentials.revokeByScope(IssuedCredentialScope.GIT_REPO, gitRepo.getId().toString()));
        return repos.stream().map(GitRepoPO::getId).toList();
    }

    private void blockAccountsAndBots(Long projectId) {
        var memberIds = projectMembers.list(projectId).stream()
                .map(ProjectMemberPO::getAccountId)
                .toList();
        if (!memberIds.isEmpty()) {
            accounts.briefsByIds(memberIds).stream()
                    .filter(po -> po.getKind() == AccountKind.BOT)
                    .forEach(po -> accounts.block(po.getId()));
        }
        for (GitInstancePO instance : gitInstances.list(new GitInstanceFilter())) {
            // GitLab project access tokens are per-repo and need the owner's delegate token to revoke,
            // which is unavailable on this platform-driven archive path.
            if (!Boolean.TRUE.equals(instance.getQuickLinkEnabled()) || !instance.getKind().isGitea()) {
                continue;
            }
            var config = instance.getQuickLinkConfig();
            var bot = config == null ? null : config.getGiteaBot();
            if (bot == null
                    || bot.getUsernamePrefix() == null || bot.getUsernamePrefix().isBlank()
                    || bot.getEmailSuffix() == null || bot.getEmailSuffix().isBlank()) {
                continue;
            }
            bots.revoke(projectId, instance.getId());
        }
    }

    private Set<Long> ownerAccounts(ProjectCreateForm form) {
        var accounts = new LinkedHashSet<Long>();
        // ownerSelf defaults to true.
        if (!Boolean.FALSE.equals(form.getOwnerSelf())) {
            accounts.add(auth.sid());
        }
        if (form.getOwners() != null) {
            accounts.addAll(form.getOwners());
        }
        return accounts;
    }
}
