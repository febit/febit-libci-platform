/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api;

import org.febit.lang.protocol.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.auth.PermissionAuthService;
import org.febit.libci.platform.common.credential.IssuedCredentialRegistry;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.ResourceType;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialScope;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.console.assembler.GitRepoAssembler;
import org.febit.libci.platform.console.assembler.IssuedCredentialAssembler;
import org.febit.libci.platform.console.auth.AuthingCache;
import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.model.credential.IssuedCredentialVO;
import org.febit.libci.platform.console.model.credential.PasswordCredentialVO;
import org.febit.libci.platform.console.model.credential.SshKeyCredentialVO;
import org.febit.libci.platform.console.model.git.*;
import org.febit.libci.platform.console.repository.GitRepoRepo;
import org.febit.libci.platform.console.repository.IssuedCredentialRepo;
import org.febit.libci.platform.jmodel.po.GitRepoPO;
import org.febit.libci.platform.jmodel.po.IssuedCredentialPO;

import java.util.List;

import static org.febit.libci.platform.test.support.IResponseAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GitRepoApiTest {

    private static final long REPO_ID = 9101L;

    @Mock
    private AppAuth auth;
    @Mock
    private AuthingCache cache;
    @Mock
    private PermissionAuthService permissionAuthService;
    @Mock
    private GitRepoRepo repo;
    @Mock
    private GitRepoAssembler gitRepoAssembler;
    @Mock
    private IssuedCredentialRepo issuedCredentials;
    @Mock
    private IssuedCredentialAssembler credentialAssembler;
    @Mock
    private IssuedCredentialRegistry credentials;

    private GitRepoApi api;

    @BeforeEach
    void setUp() {
        lenient().when(permissionAuthService.isAdmin(auth)).thenReturn(true);
        lenient().when(cache.resolveProjectId(ResourceType.GIT_REPO, REPO_ID)).thenReturn(7L);
        api = new GitRepoApi(
                auth,
                new ProjectAuthing(auth, cache, permissionAuthService),
                repo,
                gitRepoAssembler,
                credentials,
                issuedCredentials,
                credentialAssembler
        );
    }

    @Test
    void updateBasicReturnsBasicVO() {
        var po = new GitRepoPO();
        var form = new GitRepoBasicForm();
        var vo = new GitRepoBasicVO();
        when(repo.require(REPO_ID)).thenReturn(po);
        when(gitRepoAssembler.basicVO(po)).thenReturn(vo);

        var result = api.updateBasic(REPO_ID, form);

        assertThat(result)
                .isOkWithStatus(200)
                .extractingData()
                .isEqualTo(vo);
        verify(repo).updateBasic(REPO_ID, form);
    }

    @Test
    void updateSourceAttrsReturnsSourceAttrsVO() {
        var po = new GitRepoPO();
        var form = new GitRepoSourceAttrsForm();
        var vo = new GitRepoSourceAttrsVO();
        when(repo.require(REPO_ID)).thenReturn(po);
        when(gitRepoAssembler.sourceAttrsVO(po)).thenReturn(vo);

        var result = api.updateSourceAttrs(REPO_ID, form);

        assertThat(result)
                .isOkWithStatus(200)
                .extractingData()
                .isEqualTo(vo);
        verify(repo).updateSourceAttrs(REPO_ID, form);
    }

    @Test
    void updateUrlsReturnsUrlsVO() {
        var po = new GitRepoPO();
        var form = new GitRepoUrlsForm();
        var vo = new GitRepoUrlsVO();
        when(repo.require(REPO_ID)).thenReturn(po);
        when(gitRepoAssembler.urlsVO(po)).thenReturn(vo);

        var result = api.updateUrls(REPO_ID, form);

        assertThat(result)
                .isOkWithStatus(200)
                .extractingData()
                .isEqualTo(vo);
        verify(repo).updateClone(REPO_ID, form);
    }

    @Test
    void setSshCredentialReturnsCredentialVO() {
        var po = new GitRepoPO();
        var input = new GitRepoSshKeyCredentialInput();
        input.setPrivateKey(SecretString.of("PRIVATE"));
        var vo = SshKeyCredentialVO.of(null);
        when(repo.require(REPO_ID)).thenReturn(po);
        when(gitRepoAssembler.sshCredentialVO(po)).thenReturn(vo);

        var result = api.setSshCredential(REPO_ID, input);

        assertThat(result)
                .isOkWithStatus(200)
                .extractingData()
                .isEqualTo(vo);
        verify(cache).resolveProjectId(ResourceType.GIT_REPO, REPO_ID);
        verify(repo).setSshCredential(REPO_ID, input);
    }

    @Test
    void clearSshCredentialEnsuresManageIntegration() {
        var result = api.clearSshCredential(REPO_ID);

        assertThat(result)
                .isOkWithStatus(200)
                .hasNoData();
        verify(cache).resolveProjectId(ResourceType.GIT_REPO, REPO_ID);
        verify(repo).clearSshCredential(REPO_ID);
    }

    @Test
    void setPasswordCredentialReturnsCredentialVO() {
        var po = new GitRepoPO();
        var input = new GitRepoPasswordCredentialInput();
        input.setUsername("bot");
        input.setPassword(SecretString.of("s3cret"));
        var vo = PasswordCredentialVO.of("bot", null, null);
        when(repo.require(REPO_ID)).thenReturn(po);
        when(gitRepoAssembler.passwordCredentialVO(po)).thenReturn(vo);

        var result = api.setPasswordCredential(REPO_ID, input);

        assertThat(result)
                .isOkWithStatus(200)
                .extractingData()
                .isEqualTo(vo);
        verify(cache).resolveProjectId(ResourceType.GIT_REPO, REPO_ID);
        verify(repo).setPasswordCredential(REPO_ID, input);
    }

    @Test
    void clearPasswordCredentialEnsuresManageIntegration() {
        var result = api.clearPasswordCredential(REPO_ID);

        assertThat(result)
                .isOkWithStatus(200)
                .hasNoData();
        verify(cache).resolveProjectId(ResourceType.GIT_REPO, REPO_ID);
        verify(repo).clearPasswordCredential(REPO_ID);
    }

    @Test
    void revokeCredentialsRequiresRepoAndRevokesScope() {
        var result = api.revokeCredentials(REPO_ID);

        assertThat(result).isOkWithStatus(200);
        verify(cache).resolveProjectId(ResourceType.GIT_REPO, REPO_ID);
        verify(repo).require(REPO_ID);
        verify(credentials).revokeByScope(IssuedCredentialScope.GIT_REPO, "9101");
    }

    @Test
    void revokeCredentialsRejectsCallersWithoutManageIntegration() {
        var deniedService = mock(PermissionAuthService.class);
        var deniedApi = new GitRepoApi(
                auth,
                new ProjectAuthing(auth, cache, deniedService),
                repo,
                gitRepoAssembler,
                credentials,
                issuedCredentials,
                credentialAssembler
        );

        assertThrows(BusinessException.class, () -> deniedApi.revokeCredentials(REPO_ID));

        verify(repo, never()).require(REPO_ID);
        verifyNoInteractions(credentials);
    }

    @Test
    void listActiveCredentialsReturnsAssembledVOs() {
        var pos = List.of(new IssuedCredentialPO());
        var vos = List.of(new IssuedCredentialVO());
        when(issuedCredentials.listActiveByScope(IssuedCredentialScope.GIT_REPO, "9101")).thenReturn(pos);
        when(credentialAssembler.vo(pos)).thenReturn(vos);

        var result = api.listActiveCredentials(REPO_ID);

        assertThat(result)
                .isOkWithStatus(200)
                .extractingData()
                .isEqualTo(vos);
        verify(cache).resolveProjectId(ResourceType.GIT_REPO, REPO_ID);
        verify(repo).require(REPO_ID);
    }

    @Test
    void archiveOnlyFlipsTheFlag() {
        var result = api.archive(REPO_ID);

        assertThat(result).isOkWithStatus(200);
        verify(cache).resolveProjectId(ResourceType.GIT_REPO, REPO_ID);
        verify(repo).require(REPO_ID);
        verify(repo).patchArchived(REPO_ID, true);
        verifyNoInteractions(credentials, issuedCredentials);
    }

    @Test
    void unarchiveOnlyFlipsTheFlag() {
        var result = api.unarchive(REPO_ID);

        assertThat(result).isOkWithStatus(200);
        verify(repo).require(REPO_ID);
        verify(repo).requireArchived(REPO_ID);
        verify(repo).patchArchived(REPO_ID, false);
        verifyNoInteractions(credentials, issuedCredentials);
    }

    @Test
    void unlinkSoftDeletesWithoutRevokingCredentials() {
        var result = api.unlink(REPO_ID);

        assertThat(result).isOkWithStatus(200);
        verify(cache).resolveProjectId(ResourceType.GIT_REPO, REPO_ID);
        verify(repo).require(REPO_ID);
        verify(repo).unlink(REPO_ID);
        verifyNoInteractions(credentials);
    }
}
