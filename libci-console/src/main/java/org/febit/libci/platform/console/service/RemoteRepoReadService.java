/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.service;

import org.apache.commons.lang3.StringUtils;
import org.febit.lang.protocol.BusinessException;
import org.febit.lang.protocol.IResponse;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.clients.gitea.GiteaBranchApi;
import org.febit.libci.platform.clients.gitea.GiteaCommitApi;
import org.febit.libci.platform.clients.gitea.GiteaTagApi;
import org.febit.libci.platform.clients.gitea.model.GiteaBranch;
import org.febit.libci.platform.clients.gitea.model.GiteaCommit;
import org.febit.libci.platform.clients.gitea.model.GiteaCommitFilter;
import org.febit.libci.platform.clients.gitea.model.GiteaRepoSubject;
import org.febit.libci.platform.clients.gitea.model.GiteaTag;
import org.febit.libci.platform.clients.gitlab.GitLabBranchApi;
import org.febit.libci.platform.clients.gitlab.GitLabCommitApi;
import org.febit.libci.platform.clients.gitlab.GitLabTagApi;
import org.febit.libci.platform.clients.gitlab.model.GitLabBranch;
import org.febit.libci.platform.clients.gitlab.model.GitLabCommit;
import org.febit.libci.platform.clients.gitlab.model.GitLabCommitFilter;
import org.febit.libci.platform.clients.gitlab.model.GitLabProjectSubject;
import org.febit.libci.platform.clients.gitlab.model.GitLabTag;
import org.febit.libci.platform.common.crypto.CryptoException;
import org.febit.libci.platform.common.crypto.StoredValueCipher;
import org.febit.libci.platform.common.domain.git.CommitStats;
import org.febit.libci.platform.common.domain.git.GitRefKind;
import org.febit.libci.platform.common.git.GitShas;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.console.repository.GitInstanceRepo;
import org.febit.libci.platform.console.repository.GitRepoRepo;
import org.febit.libci.platform.console.util.ConsoleErrors;
import org.febit.libci.platform.console.util.GitLabErrors;
import org.febit.libci.platform.console.util.GiteaErrors;
import org.febit.libci.platform.jmodel.po.GitCommitPO;
import org.febit.libci.platform.jmodel.po.GitRefPO;
import org.febit.libci.platform.jmodel.po.GitRepoPO;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Function;

@Slf4j
@Service
@lombok.RequiredArgsConstructor
public class RemoteRepoReadService {

    private static final int SCAN_PAGE_SIZE = 100;
    private static final int MAX_SCAN_PAGES = 5;

    private final GitRepoRepo gitRepoRepo;
    private final GitInstanceRepo instanceRepo;
    private final GitInstanceCache instanceCache;
    private final StoredValueCipher cipher;
    private final GiteaBranchApi giteaBranchApi;
    private final GiteaTagApi giteaTagApi;
    private final GiteaCommitApi giteaCommitApi;
    private final GitLabBranchApi gitLabBranchApi;
    private final GitLabTagApi gitLabTagApi;
    private final GitLabCommitApi gitLabCommitApi;

    private static boolean isUpstreamError(BusinessException e) {
        var code = e.getCode();
        return code.startsWith(GiteaErrors.CODE_PREFIX) || code.startsWith(GitLabErrors.CODE_PREFIX);
    }

    private static <T> List<T> scan(
            String provider,
            BiConsumer<IResponse<?>, String> fail,
            String action,
            Function<Pagination, IResponse<Page<T>>> fetchPage
    ) {
        var all = new ArrayList<T>();
        for (int page = 1; page <= MAX_SCAN_PAGES; page++) {
            var response = fetchPage.apply(Pagination.of(page, SCAN_PAGE_SIZE));
            fail.accept(response, action);
            var result = response.getData();
            var rows = rowsOf(result);
            all.addAll(rows);
            if (rows.size() < SCAN_PAGE_SIZE) {
                return all;
            }
            var total = result == null ? 0 : result.getMeta().getTotal();
            if (total > rows.size() && all.size() >= total) {
                return all;
            }
        }
        log.warn("[{}] Scan capped at {} pages for {} ({} rows)", provider, MAX_SCAN_PAGES, action, all.size());
        return all;
    }

    private static GitRefPO giteaBranchRef(Long repoId, GiteaBranch branch) {
        var po = baseRef(repoId, GitRefKind.BRANCH, branch.name());
        var commit = branch.commit();
        po.setCommitSha(commit.id());
        po.setCommitTitle(firstLine(commit.message()));
        po.setCommittedAt(commit.timestamp());
        return po;
    }

    private static GitRefPO giteaTagRef(Long repoId, GiteaTag tag) {
        var po = baseRef(repoId, GitRefKind.TAG, tag.name());
        po.setCommitSha(tag.commit().sha());
        po.setCommittedAt(tag.commit().created());
        return po;
    }

    private static GitRefPO gitLabBranchRef(Long repoId, GitLabBranch branch) {
        var po = baseRef(repoId, GitRefKind.BRANCH, branch.name());
        var commit = branch.commit();
        if (commit != null) {
            po.setCommitSha(commit.id());
            po.setCommitTitle(firstLine(commit.message()));
            po.setCommittedAt(commit.committedDate());
        }
        return po;
    }

    private static GitRefPO gitLabTagRef(Long repoId, GitLabTag tag) {
        var po = baseRef(repoId, GitRefKind.TAG, tag.name());
        var commit = tag.commit();
        if (commit != null) {
            po.setCommitSha(commit.id());
            po.setCommittedAt(commit.committedDate());
        }
        return po;
    }

    private static GitRefPO baseRef(Long repoId, GitRefKind kind, String name) {
        var po = new GitRefPO();
        po.setRepoId(repoId);
        po.setKind(kind);
        po.setName(name);
        return po;
    }

    private static GitCommitPO giteaCommitPO(GiteaCommit commit) {
        var po = new GitCommitPO();
        var detail = commit.commit();
        po.setSha(commit.sha());
        po.setShortSha(GitShas.shortSha(commit.sha()));
        po.setTitle(firstLine(detail.message()));
        po.setMessage(detail.message());
        po.setAuthorName(detail.author().name());
        po.setAuthorEmail(detail.author().email());
        po.setAuthoredAt(detail.author().date());
        po.setCommitterName(detail.committer().name());
        po.setCommitterEmail(detail.committer().email());
        po.setCommittedAt(detail.committer().date());
        po.setStats(giteaStatsOf(commit.stats()));
        return po;
    }

    private static GitCommitPO gitLabCommitPO(GitLabCommit commit) {
        var po = new GitCommitPO();
        po.setSha(commit.id());
        po.setShortSha(commit.shortId() != null ? commit.shortId() : GitShas.shortSha(commit.id()));
        po.setTitle(firstLine(commit.message()));
        po.setMessage(commit.message());
        po.setAuthorName(commit.authorName());
        po.setAuthorEmail(commit.authorEmail());
        po.setAuthoredAt(commit.authoredDate());
        po.setCommitterName(commit.committerName());
        po.setCommitterEmail(commit.committerEmail());
        po.setCommittedAt(commit.committedDate());
        po.setStats(gitLabStatsOf(commit.stats()));
        return po;
    }

    @Nullable
    private static CommitStats giteaStatsOf(GiteaCommit.@Nullable Stats stats) {
        if (stats == null) {
            return null;
        }
        var vo = new CommitStats();
        vo.setAdditions(intOf(stats.additions()));
        vo.setDeletions(intOf(stats.deletions()));
        return vo;
    }

    @Nullable
    private static CommitStats gitLabStatsOf(GitLabCommit.@Nullable Stats stats) {
        if (stats == null) {
            return null;
        }
        var vo = new CommitStats();
        vo.setAdditions(stats.additions());
        vo.setDeletions(stats.deletions());
        return vo;
    }

    @Nullable
    private static Integer intOf(@Nullable Long value) {
        return value == null ? null : value.intValue();
    }

    private static String firstLine(@Nullable String message) {
        if (message == null || message.isEmpty()) {
            return "";
        }
        var idx = message.indexOf('\n');
        return (idx < 0 ? message : message.substring(0, idx)).trim();
    }

    private static <T> List<T> rowsOf(@Nullable Page<T> page) {
        var rows = page == null ? null : page.getRows();
        return rows == null ? List.of() : rows;
    }

    private static GiteaRepoSubject giteaSubject(RemoteRepoTarget target) {
        var slash = target.path().lastIndexOf('/');
        return GiteaRepoSubject.builder()
                .baseUrl(target.apiBaseUrl())
                .basicAuth(target.username(), target.secret())
                .owner(target.path().substring(0, slash))
                .repo(target.path().substring(slash + 1))
                .build();
    }

    private static GitLabProjectSubject gitLabSubject(RemoteRepoTarget target) {
        return GitLabProjectSubject.builder()
                .baseUrl(target.apiBaseUrl())
                .privateToken(target.secret())
                .project(target.path())
                .build();
    }

    public List<GitRefPO> listRefs(
            GitRepoPO po,
            RemoteRepoTarget target,
            @Nullable GitRefKind kind,
            @Nullable String q
    ) {
        try {
            return target.kind().isGitea()
                    ? listGiteaRefs(po, target, kind, q)
                    : listGitLabRefs(po, target, kind, q);
        } catch (BusinessException e) {
            if (isUpstreamError(e)) {
                throw ConsoleErrors.CONSOLE_REMOTE_REQUEST_FAILED.exception(
                        "Read remote refs failed for repo {0}", po.getId(), e);
            }
            throw e;
        }
    }

    private List<GitRefPO> listGiteaRefs(
            GitRepoPO po, RemoteRepoTarget target, @Nullable GitRefKind kind, @Nullable String q
    ) {
        var subject = giteaSubject(target);
        var pos = new ArrayList<GitRefPO>();
        if (kind == null || kind == GitRefKind.BRANCH) {
            var branches = scan("Gitea", GiteaErrors.GITEA_REQUEST_FAILED::failedFrom,
                    "list branches of " + target.path(),
                    page -> giteaBranchApi.list(subject, page, q));
            for (var branch : branches) {
                pos.add(giteaBranchRef(po.getId(), branch));
            }
        }
        if (kind == null || kind == GitRefKind.TAG) {
            var tags = scan("Gitea", GiteaErrors.GITEA_REQUEST_FAILED::failedFrom,
                    "list tags of " + target.path(),
                    page -> giteaTagApi.list(subject, page));
            for (var tag : filterGiteaTags(tags, q)) {
                pos.add(giteaTagRef(po.getId(), tag));
            }
        }
        return pos;
    }

    private List<GitRefPO> listGitLabRefs(
            GitRepoPO po, RemoteRepoTarget target, @Nullable GitRefKind kind, @Nullable String q
    ) {
        var subject = gitLabSubject(target);
        var pos = new ArrayList<GitRefPO>();
        if (kind == null || kind == GitRefKind.BRANCH) {
            var branches = scan("GitLab", GitLabErrors.GITLAB_REQUEST_FAILED::failedFrom,
                    "list branches of " + target.path(),
                    page -> gitLabBranchApi.list(subject, page, q));
            for (var branch : branches) {
                pos.add(gitLabBranchRef(po.getId(), branch));
            }
        }
        if (kind == null || kind == GitRefKind.TAG) {
            var tags = scan("GitLab", GitLabErrors.GITLAB_REQUEST_FAILED::failedFrom,
                    "list tags of " + target.path(),
                    page -> gitLabTagApi.list(subject, page));
            for (var tag : filterGitLabTags(tags, q)) {
                pos.add(gitLabTagRef(po.getId(), tag));
            }
        }
        return pos;
    }

    private static <T> List<T> filterTags(List<T> tags, @Nullable String q, Function<T, String> nameOf) {
        if (StringUtils.isBlank(q)) {
            return tags;
        }
        var keyword = q.toLowerCase(Locale.ROOT);
        return tags.stream()
                .filter(tag -> nameOf.apply(tag).toLowerCase(Locale.ROOT).contains(keyword))
                .toList();
    }

    private static List<GiteaTag> filterGiteaTags(List<GiteaTag> tags, @Nullable String q) {
        return filterTags(tags, q, GiteaTag::name);
    }

    private static List<GitLabTag> filterGitLabTags(List<GitLabTag> tags, @Nullable String q) {
        return filterTags(tags, q, GitLabTag::name);
    }

    public Page<GitCommitPO> listCommits(Long repoId, @Nullable String ref, Pagination page) {
        var po = gitRepoRepo.require(repoId);
        var target = tryResolveTarget(po);
        if (target == null) {
            throw ConsoleErrors.CONSOLE_REMOTE_SOURCE_UNAVAILABLE.exception(
                    "Remote source is unavailable for repo {0}", repoId);
        }
        var gitRef = StringUtils.isBlank(ref) ? po.getDefaultBranch() : ref;
        try {
            return target.kind().isGitea()
                    ? listGiteaCommits(target, gitRef, page)
                    : listGitLabCommits(target, gitRef, page);
        } catch (BusinessException e) {
            if (isUpstreamError(e)) {
                throw ConsoleErrors.CONSOLE_REMOTE_REQUEST_FAILED.exception(
                        "Read remote commits failed for repo {0}", repoId, e);
            }
            throw e;
        }
    }

    private Page<GitCommitPO> listGiteaCommits(RemoteRepoTarget target, @Nullable String ref, Pagination page) {
        var subject = giteaSubject(target);
        var filter = GiteaCommitFilter.builder().sha(ref).stat(true).build();
        var response = giteaCommitApi.list(subject, page, filter);
        GiteaErrors.GITEA_REQUEST_FAILED.failedFrom(response, "list commits of " + target.path());
        return response.getData().map(RemoteRepoReadService::giteaCommitPO);
    }

    private Page<GitCommitPO> listGitLabCommits(RemoteRepoTarget target, @Nullable String ref, Pagination page) {
        var subject = gitLabSubject(target);
        var filter = GitLabCommitFilter.builder().refName(ref).withStats(true).build();
        var response = gitLabCommitApi.list(subject, page, filter);
        GitLabErrors.GITLAB_REQUEST_FAILED.failedFrom(response, "list commits of " + target.path());
        return response.getData().map(RemoteRepoReadService::gitLabCommitPO);
    }

    @Nullable
    public RemoteRepoTarget tryResolveTarget(GitRepoPO po) {
        var kind = instanceRepo.require(po.getInstanceId()).getKind();
        if (!kind.isGitea() && !kind.isGitlab()) {
            log.debug("[Remote] Remote source unavailable: repo={} kind={}", po.getId(), kind);
            return null;
        }
        var credential = po.getPasswordCredential();
        var path = po.getPath();
        if (credential == null || StringUtils.isBlank(path)) {
            log.debug("[Remote] Remote source unavailable: repo={} credentialReady={} path={}",
                    po.getId(), credential != null, path);
            return null;
        }
        if (kind.isGitea()) {
            var slash = path.lastIndexOf('/');
            if (slash <= 0 || slash == path.length() - 1) {
                log.debug("[Remote] Remote source unavailable: repo={} path={}", po.getId(), path);
                return null;
            }
        }
        String plaintext;
        try {
            plaintext = cipher.decryptUtf8(credential, credential.password());
        } catch (CryptoException e) {
            log.warn("[Remote] Failed to decrypt credential: repo={}", po.getId(), e);
            return null;
        }
        return new RemoteRepoTarget(
                kind,
                instanceCache.apiBaseUrl(po.getInstanceId()),
                path,
                credential.username(),
                SecretString.of(plaintext)
        );
    }
}
