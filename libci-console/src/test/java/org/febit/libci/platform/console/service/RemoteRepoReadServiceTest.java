/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.service;

import org.febit.lang.protocol.IResponse;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import org.febit.libci.platform.clients.gitea.GiteaBranchApi;
import org.febit.libci.platform.clients.gitea.GiteaCommitApi;
import org.febit.libci.platform.clients.gitea.GiteaTagApi;
import org.febit.libci.platform.clients.gitea.model.GiteaBranch;
import org.febit.libci.platform.clients.gitea.model.GiteaCommit;
import org.febit.libci.platform.clients.gitea.model.GiteaCommitFilter;
import org.febit.libci.platform.clients.gitea.model.GiteaCommitMeta;
import org.febit.libci.platform.clients.gitea.model.GiteaTag;
import org.febit.libci.platform.clients.gitlab.GitLabBranchApi;
import org.febit.libci.platform.clients.gitlab.GitLabCommitApi;
import org.febit.libci.platform.clients.gitlab.GitLabTagApi;
import org.febit.libci.platform.clients.gitlab.model.GitLabBranch;
import org.febit.libci.platform.clients.gitlab.model.GitLabCommit;
import org.febit.libci.platform.common.crypto.CryptoException;
import org.febit.libci.platform.common.crypto.StoredValueCipher;
import org.febit.libci.platform.common.domain.common.PasswordCredential;
import org.febit.libci.platform.common.domain.crypto.CryptoKeyRef;
import org.febit.libci.platform.common.domain.git.GitInstanceKind;
import org.febit.libci.platform.common.domain.git.GitRefKind;
import org.febit.libci.platform.common.domain.git.GitRepoSourceAttrs;
import org.febit.libci.platform.console.repository.GitInstanceRepo;
import org.febit.libci.platform.console.repository.GitRepoRepo;
import org.febit.libci.platform.jmodel.po.GitInstancePO;
import org.febit.libci.platform.jmodel.po.GitRepoPO;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.febit.libci.platform.test.support.BusinessExceptionAssertions.assertBusinessFailure;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RemoteRepoReadServiceTest {

    private static final Long REPO_ID = 9101L;
    private static final Long INSTANCE_ID = 9201L;
    private static final int SCAN_PAGE_SIZE = 100;
    private static final int MAX_SCAN_PAGES = 5;
    private static final Instant TIMESTAMP = Instant.parse("2026-03-01T00:00:00Z");

    @Mock
    private GitRepoRepo gitRepoRepo;
    @Mock
    private GitInstanceRepo instanceRepo;
    @Mock
    private GitInstanceCache instanceCache;
    @Mock
    private StoredValueCipher cipher;
    @Mock
    private GiteaBranchApi branchApi;
    @Mock
    private GiteaTagApi tagApi;
    @Mock
    private GiteaCommitApi commitApi;
    @Mock
    private GitLabBranchApi gitLabBranchApi;
    @Mock
    private GitLabTagApi gitLabTagApi;
    @Mock
    private GitLabCommitApi gitLabCommitApi;

    @InjectMocks
    private RemoteRepoReadService service;

    private static GitRepoPO repo() {
        var po = new GitRepoPO();
        po.setId(REPO_ID);
        po.setInstanceId(INSTANCE_ID);
        po.setPath("acme/demo");
        po.setDefaultBranch("main");
        var attrs = new GitRepoSourceAttrs();
        attrs.setOrgPath("acme");
        po.setSourceAttrs(attrs);
        po.setPasswordCredential(new PasswordCredential(new CryptoKeyRef("key-1", "v1"), "git-user", null));
        return po;
    }

    private static GiteaBranch branch(String name, String message) {
        var commit = new GiteaBranch.Commit(
                "sha-" + name, message, null, TIMESTAMP, null, null, null, null, null, null);
        return new GiteaBranch(name, commit, null, null, null, null, null, null, null);
    }

    private static GiteaTag tag(String name, Instant created) {
        return new GiteaTag(name, "tag-id", null,
                new GiteaCommitMeta("sha-" + name, null, created), null, null);
    }

    private static GiteaCommit giteaCommit(String sha, GiteaCommit.Stats stats) {
        var author = new GiteaCommit.CommitUser(TIMESTAMP, "author@example", "Author");
        var committer = new GiteaCommit.CommitUser(TIMESTAMP, "committer@example", "Committer");
        var detail = new GiteaCommit.Detail(author, committer, "subject line\nbody", null, null, null);
        return new GiteaCommit(sha, null, null, TIMESTAMP, null, null, detail, null, null, stats);
    }

    private static GitLabBranch gitLabBranch(String name) {
        var commit = new GitLabCommit(
                "gl-" + name, null, null, "subject of " + name, null,
                null, null, null, null, null, TIMESTAMP, null, null, null, null
        );
        return new GitLabBranch(name, null, null, null, null, null, null, commit);
    }

    @BeforeEach
    void stubInstance() {
        var instance = new GitInstancePO();
        instance.setId(INSTANCE_ID);
        instance.setKind(GitInstanceKind.GITEA_CE);
        when(instanceRepo.require(INSTANCE_ID)).thenReturn(instance);
        when(instanceCache.apiBaseUrl(INSTANCE_ID)).thenReturn("https://gitea.example");
    }

    private RemoteRepoTarget givenResolvableTarget() throws CryptoException {
        when(gitRepoRepo.require(REPO_ID)).thenReturn(repo());
        when(cipher.decryptUtf8(any(), any())).thenReturn("secret");
        return service.tryResolveTarget(repo());
    }

    @Test
    void tryResolveTargetPreservesFullPath() throws CryptoException {
        var po = repo();
        po.setPath("demo/libci-platform");
        when(cipher.decryptUtf8(any(), any())).thenReturn("secret");

        var target = service.tryResolveTarget(po);

        assertNotNull(target);
        assertEquals("demo/libci-platform", target.path());
        assertEquals(GitInstanceKind.GITEA_CE, target.kind());
    }

    @Test
    void tryResolveTargetReturnsNullForUnavailableSource() throws CryptoException {
        var po = repo();
        po.setPasswordCredential(null);
        assertNull(service.tryResolveTarget(po));

        po = repo();
        when(cipher.decryptUtf8(any(), any())).thenThrow(new CryptoException("bad key"));
        assertNull(service.tryResolveTarget(po));

        var instance = new GitInstancePO();
        instance.setId(INSTANCE_ID);
        instance.setKind(GitInstanceKind.GITHUB);
        when(instanceRepo.require(INSTANCE_ID)).thenReturn(instance);
        assertNull(service.tryResolveTarget(repo()));
    }

    @Test
    void tryResolveTargetReturnsNullForMissingPath() {
        var po = repo();
        po.setPath(null);

        assertNull(service.tryResolveTarget(po));
    }

    @Test
    void listRefsMapsBranches() throws CryptoException {
        var target = givenResolvableTarget();
        when(branchApi.list(any(), any(), any())).thenReturn(IResponse.ok(Page.of(1, SCAN_PAGE_SIZE, 2,
                List.of(branch("main", "subject of main\nbody"), branch("dev", "dev")))));

        var vos = service.listRefs(repo(), target, GitRefKind.BRANCH, "q");

        assertThat(vos).hasSize(2);
        var first = vos.get(0);
        assertEquals(REPO_ID, first.getRepoId());
        assertEquals(GitRefKind.BRANCH, first.getKind());
        assertEquals("subject of main", first.getCommitTitle());
    }

    @Test
    void scanIsCappedAtMaxScanPages() throws CryptoException {
        var target = givenResolvableTarget();
        var fullPage = Page.of(1, SCAN_PAGE_SIZE, SCAN_PAGE_SIZE,
                new ArrayList<>(Collections.nCopies(SCAN_PAGE_SIZE, branch("b", "b"))));
        when(branchApi.list(any(), any(), any())).thenReturn(IResponse.ok(fullPage));

        var vos = service.listRefs(repo(), target, GitRefKind.BRANCH, null);

        assertThat(vos).hasSize(MAX_SCAN_PAGES * SCAN_PAGE_SIZE);
        verify(branchApi, times(MAX_SCAN_PAGES)).list(any(), any(), any());
    }

    @Test
    void scanStopsWhenReportedTotalReached() throws CryptoException {
        var target = givenResolvableTarget();
        var fullPage = Page.of(1, SCAN_PAGE_SIZE, SCAN_PAGE_SIZE * 2,
                new ArrayList<>(Collections.nCopies(SCAN_PAGE_SIZE, branch("b", "b"))));
        when(branchApi.list(any(), any(), any())).thenReturn(IResponse.ok(fullPage));

        var vos = service.listRefs(repo(), target, GitRefKind.BRANCH, null);

        assertThat(vos).hasSize(SCAN_PAGE_SIZE * 2);
        verify(branchApi, times(2)).list(any(), any(), any());
    }

    @Test
    void scanStopsAtFirstShortPageAndToleratesMissingRows() throws CryptoException {
        var target = givenResolvableTarget();
        when(branchApi.list(any(), any(), any())).thenReturn(IResponse.ok(Page.of(1, SCAN_PAGE_SIZE, 1,
                List.of(branch("main", "main")))));

        var vos = service.listRefs(repo(), target, GitRefKind.BRANCH, null);

        assertThat(vos).hasSize(1);
        verify(branchApi, times(1)).list(any(), any(), any());
    }

    @Test
    void listRefsMapsUpstreamFailureToRemoteError() throws CryptoException {
        var target = givenResolvableTarget();
        when(branchApi.list(any(), any(), any())).thenReturn(IResponse.failed(500, "INTERNAL", "boom"));

        assertBusinessFailure("CONSOLE_REMOTE_REQUEST_FAILED",
                () -> service.listRefs(repo(), target, GitRefKind.BRANCH, null));
    }

    @Test
    void listRefsMergesKindsWhenKindIsOmitted() throws CryptoException {
        var target = givenResolvableTarget();
        when(branchApi.list(any(), any(), any())).thenReturn(IResponse.ok(Page.of(1, SCAN_PAGE_SIZE, 1,
                List.of(branch("main", "main")))));
        when(tagApi.list(any(), any())).thenReturn(IResponse.ok(Page.of(1, SCAN_PAGE_SIZE, 1,
                List.of(tag("v1", TIMESTAMP)))));

        var vos = service.listRefs(repo(), target, null, null);

        assertThat(vos).hasSize(2);
        assertEquals("main", vos.get(0).getName());
        assertEquals("v1", vos.get(1).getName());
    }

    @Test
    void listRefsFiltersTagsLocallyWhenQueryGiven() throws CryptoException {
        var target = givenResolvableTarget();
        when(tagApi.list(any(), any())).thenReturn(IResponse.ok(Page.of(1, SCAN_PAGE_SIZE, 2,
                List.of(tag("v1.2", TIMESTAMP), tag("release", TIMESTAMP)))));

        var vos = service.listRefs(repo(), target, GitRefKind.TAG, "V1");

        assertThat(vos).hasSize(1);
        assertEquals("v1.2", vos.get(0).getName());
    }

    @Test
    void listCommitsMapsRemoteCommit() throws CryptoException {
        givenResolvableTarget();
        when(commitApi.list(any(), any(), any())).thenReturn(IResponse.ok(Page.of(1, 20, 1,
                List.of(giteaCommit("0123456789abcdef", new GiteaCommit.Stats(3L, 4L, 7L))))));

        var page = service.listCommits(REPO_ID, "dev", Pagination.of(1, 20));

        var vo = page.getRows().get(0);
        assertEquals("0123456789abcdef", vo.getSha());
        assertEquals("0123456789", vo.getShortSha());
        assertEquals("subject line", vo.getTitle());
        assertEquals("subject line\nbody", vo.getMessage());
        assertEquals(3, vo.getStats().getAdditions());
        assertEquals(4, vo.getStats().getDeletions());
    }

    @Test
    void listCommitsUsesDefaultBranchForBlankRef() throws CryptoException {
        givenResolvableTarget();
        when(commitApi.list(any(), any(), any())).thenReturn(IResponse.ok(Page.of(1, 20, 0, List.of())));

        service.listCommits(REPO_ID, "   ", Pagination.of(1, 20));

        var filter = ArgumentCaptor.forClass(GiteaCommitFilter.class);
        verify(commitApi).list(any(), any(), filter.capture());
        assertEquals("main", filter.getValue().sha());
        assertTrue(filter.getValue().stat());
    }

    @Test
    void listRefsMapsGitLabBranches() throws CryptoException {
        var po = repo();
        var instance = new GitInstancePO();
        instance.setId(INSTANCE_ID);
        instance.setKind(GitInstanceKind.GITLAB_CE);
        when(instanceRepo.require(INSTANCE_ID)).thenReturn(instance);
        when(cipher.decryptUtf8(any(), any())).thenReturn("secret");
        var target = service.tryResolveTarget(po);
        when(gitLabBranchApi.list(any(), any(), any())).thenReturn(IResponse.ok(Page.of(1, SCAN_PAGE_SIZE, 1,
                List.of(gitLabBranch("main")))));

        var vos = service.listRefs(po, target, GitRefKind.BRANCH, null);

        assertThat(vos).hasSize(1);
        assertEquals("main", vos.getFirst().getName());
        assertEquals("gl-main", vos.getFirst().getCommitSha());
        assertEquals("subject of main", vos.getFirst().getCommitTitle());
    }

    @Test
    void listCommitsRejectsUnavailableRemoteSource() {
        var po = repo();
        po.setPasswordCredential(null);
        when(gitRepoRepo.require(REPO_ID)).thenReturn(po);

        assertBusinessFailure("CONSOLE_REMOTE_SOURCE_UNAVAILABLE",
                () -> service.listCommits(REPO_ID, "dev", Pagination.of(1, 20)));
        verify(commitApi, never()).list(any(), any(), any());
    }
}
