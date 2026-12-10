/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.bouncycastle.openssl.jcajce.JcaMiscPEMGenerator;
import org.bouncycastle.util.io.pem.PemWriter;
import org.febit.common.jooq.SearchForm;
import org.febit.lang.protocol.BusinessException;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.activity.Activities;
import org.febit.libci.platform.common.crypto.CryptoException;
import org.febit.libci.platform.common.crypto.StoredValueCipher;
import org.febit.libci.platform.common.domain.activity.ProjectActivityEvent;
import org.febit.libci.platform.common.domain.activity.ProjectActivityType;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.ci.CiOption;
import org.febit.libci.platform.common.domain.common.PasswordCredential;
import org.febit.libci.platform.common.domain.common.SshKeyAlgorithm;
import org.febit.libci.platform.common.domain.common.SshKeyCredential;
import org.febit.libci.platform.common.domain.crypto.CipherBlob;
import org.febit.libci.platform.common.domain.crypto.CipherPayload;
import org.febit.libci.platform.common.domain.crypto.CryptoKeyRef;
import org.febit.libci.platform.common.domain.git.GitInstanceBaseUrls;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.console.model.activity.data.GitRepoArchivedData;
import org.febit.libci.platform.console.model.activity.data.GitRepoUnarchivedData;
import org.febit.libci.platform.console.model.activity.data.GitRepoUnlinkedData;
import org.febit.libci.platform.console.model.git.*;
import org.febit.libci.platform.console.repository.dao.GitInstanceDao;
import org.febit.libci.platform.console.repository.dao.GitRepoDao;
import org.febit.libci.platform.jmodel.po.GitInstancePO;
import org.febit.libci.platform.jmodel.po.GitRepoPO;

import java.io.IOException;
import java.io.StringWriter;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.spec.ECGenParameterSpec;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.febit.libci.platform.test.support.BusinessExceptionAssertions.assertBusinessFailure;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@code path} is unique per instance rather than per project, mirroring {@code uk_git_repo_instance_id_path}.
 */
@ExtendWith(MockitoExtension.class)
class GitRepoRepoTest {

    private static final Long REPO_ID = 9101L;
    private static final Long OTHER_ID = 9102L;
    private static final Long INSTANCE_ID = 9201L;
    private static final String SSH_KEY = rsaPemKey();
    private static final String OPENSSH_KEY = """
            -----BEGIN OPENSSH PRIVATE KEY-----
            b3BlbnNzaC1rZXktdjEAAAAABG5vbmUAAAAEbm9uZQAAAAAAAAABAAAAMwAAAAtzc2gtZW
            QyNTUxOQAAACBhTIoO0xK0rRd0qU3G7iCbOoClihzkfOZ6wt0+2e0mrQAAAIhnd1i6Z3dY
            ugAAAAtzc2gtZWQyNTUxOQAAACBhTIoO0xK0rRd0qU3G7iCbOoClihzkfOZ6wt0+2e0mrQ
            AAAEBAD+tQUdB5hdtft+jHD6uQiOixXnkWgFEQbJ+gEgLQKWFMig7TErStF3SpTcbuIJs6
            gKWKHOR85nrC3T7Z7SatAAAABHRlc3QB
            -----END OPENSSH PRIVATE KEY-----
            """;
    private static final String ENCRYPTED_OPENSSH_KEY = """
            -----BEGIN OPENSSH PRIVATE KEY-----
            b3BlbnNzaC1rZXktdjEAAAAACmFlczI1Ni1jdHIAAAAGYmNyeXB0AAAAGAAAABBHvwFrij
            rZtvpFknRnokrxAAAAGAAAAAEAAAAzAAAAC3NzaC1lZDI1NTE5AAAAIHHM4NL3gjgHUL7j
            X3aZOF4/POdNITMZ66WeQXWb5oqSAAAAkNP5Dns/SWfuAHjBqB5/csR3RiWTRKt3oM1DtC
            5HaSFd2OxUkzwe5WVLDJqGsh76as88veiJprVWcQGE64CD8nWeG8Z6zlk+Yc72PLq6+KT2
            QRYcvKj+/AMakFGwwotD2NdXMN/miLQfY2O63+LyC0iUYAf+n+BJX+ERqC9ZW46dk4GzS5
            qy4x4jzii4D+n+dA==
            -----END OPENSSH PRIVATE KEY-----
            """;
    private static final String ENCRYPTED_OPENSSH_PASSPHRASE = "secret";
    private static final CryptoKeyRef KEY = new CryptoKeyRef("git-repo", "v1");
    private static final CryptoKeyRef OTHER_KEY = new CryptoKeyRef("git-repo", "v2");
    private static final CipherBlob BLOB = new CipherBlob("iv", "ct");
    private static final CipherBlob PASSPHRASE_BLOB = new CipherBlob("iv2", "ct2");
    private static final CipherPayload PAYLOAD = new CipherPayload(KEY, BLOB);
    private static final CipherPayload PASSPHRASE_PAYLOAD = new CipherPayload(KEY, PASSPHRASE_BLOB);

    @Mock
    private AppAuth auth;
    @Mock
    private GitRepoDao dao;
    @Mock
    private GitInstanceDao gitInstanceDao;
    @Mock
    private Activities activities;
    @Mock
    private StoredValueCipher cipher;

    @InjectMocks
    private GitRepoRepo repo;

    private static GitRepoPO gitRepo(long projectId) {
        var po = new GitRepoPO();
        po.setId(REPO_ID);
        po.setInstanceId(INSTANCE_ID);
        po.setProjectId(projectId);
        po.setName("repo");
        po.setPath("team/repo");
        return po;
    }

    private static GitRepoCreateForm createForm() {
        var form = new GitRepoCreateForm();
        form.setInstanceId(INSTANCE_ID);
        form.setName("repo");
        form.setPath("team/repo");
        return form;
    }

    private void stubInstance() {
        var instance = new GitInstancePO();
        instance.setId(INSTANCE_ID);
        instance.setName("gh");
        instance.setBaseUrls(GitInstanceBaseUrls.empty());
        when(gitInstanceDao.findById(INSTANCE_ID)).thenReturn(instance);
    }

    private void stubActiveRepo() {
        var po = gitRepo(7L);
        po.setArchived(false);
        when(dao.findActiveById(REPO_ID)).thenReturn(po);
    }

    private ProjectActivityEvent capturedPublishedEvent() {
        var captor = ArgumentCaptor.forClass(ProjectActivityEvent.Builder.class);
        verify(activities, times(1)).publish(captor.capture());
        return captor.getValue().build();
    }

    @Test
    void requireThrowsWhenTheRepoIsMissing() {
        when(dao.findById(REPO_ID)).thenReturn(null);

        assertThatThrownBy(() -> repo.require(REPO_ID)).isInstanceOf(BusinessException.class);
    }

    @Test
    void requireNotArchivedThrowsWhenTheRepoIsMissing() {
        assertBusinessFailure("CONSOLE_REPO_NOT_FOUND", () -> repo.requireNotArchived(null));
        verifyNoInteractions(dao);
    }

    @Test
    void requireNotArchivedThrowsWhenTheRepoIsArchived() {
        var po = gitRepo(7L);
        po.setArchived(true);
        when(dao.findActiveById(REPO_ID)).thenReturn(po);

        assertBusinessFailure("CONSOLE_REPO_ARCHIVED", () -> repo.requireNotArchived(REPO_ID));
    }

    @Test
    void requireNotArchivedAcceptsAnActiveRepo() {
        var po = gitRepo(7L);
        po.setArchived(false);
        when(dao.findActiveById(REPO_ID)).thenReturn(po);

        assertDoesNotThrow(() -> repo.requireNotArchived(REPO_ID));
    }

    @Test
    void requireArchivedRejectsMissingAndActiveRepos() {
        assertBusinessFailure("CONSOLE_REPO_NOT_FOUND", () -> repo.requireArchived(null));

        var po = gitRepo(7L);
        po.setArchived(false);
        when(dao.findActiveById(REPO_ID)).thenReturn(po);

        assertBusinessFailure("CONSOLE_REPO_STATE_CONFLICT", () -> repo.requireArchived(REPO_ID));
    }

    @Test
    void requireArchivedAcceptsAnArchivedRepo() {
        var po = gitRepo(7L);
        po.setArchived(true);
        when(dao.findActiveById(REPO_ID)).thenReturn(po);

        assertDoesNotThrow(() -> repo.requireArchived(REPO_ID));
    }

    @Test
    void findNameByIdPassesTheNullableResultThrough() {
        when(dao.findNameById(REPO_ID)).thenReturn(null);
        when(dao.findNameById(OTHER_ID)).thenReturn("repo");

        assertThat(repo.findNameById(REPO_ID)).isNull();
        assertThat(repo.findNameById(OTHER_ID)).isEqualTo("repo");
    }

    @Test
    void findProjectIdByIdPassesTheNullableResultThrough() {
        when(dao.findProjectIdById(REPO_ID)).thenReturn(null);

        assertThat(repo.findProjectIdById(REPO_ID)).isNull();
    }

    @Test
    void searchReturnsTheDaoPage() {
        var page = Page.of(1, 20, 1, List.of(gitRepo(7L)));
        when(dao.page(any(Pagination.class), any(SearchForm.class))).thenReturn(page);

        assertThat(repo.search(Pagination.of(1, 20), new GitRepoFilter())).isSameAs(page);
    }

    @Test
    void listReturnsTheDaoRows() {
        var rows = List.of(gitRepo(7L));
        when(dao.listBy(any(SearchForm.class))).thenReturn(rows);

        assertThat(repo.list(new GitRepoFilter())).isSameAs(rows);
    }

    @Test
    void requireReturnsTheStoredRepo() {
        var po = gitRepo(7L);
        when(dao.findById(REPO_ID)).thenReturn(po);

        assertThat(repo.require(REPO_ID)).isSameAs(po);
    }

    @Test
    void createRejectsAPathAlreadyBoundOnTheInstance() {
        stubInstance();
        when(dao.existsByInstanceIdAndPath(eq(INSTANCE_ID), eq("team/repo"), isNull())).thenReturn(true);

        assertThatThrownBy(() -> repo.create(7L, createForm()))
                .isInstanceOf(BusinessException.class);

        verify(dao, times(0)).insert(any(GitRepoPO.class));
    }

    @Test
    void createSetsTheDefaultsAndRecordsTheLink() {
        stubInstance();
        when(dao.existsByInstanceIdAndPath(eq(INSTANCE_ID), eq("team/repo"), isNull())).thenReturn(false);
        doAnswer(inv -> {
            inv.<GitRepoPO>getArgument(0).setId(REPO_ID);
            return 1;
        }).when(dao).insert(any(GitRepoPO.class));

        var po = repo.create(7L, createForm());

        assertThat(po.getProjectId()).isEqualTo(7L);
        assertThat(po.getDescription()).isEmpty();
        assertThat(po.getArchived()).isFalse();
        assertThat(po.getDefaultBranch()).isEqualTo(CiOption.Defaults.BRANCH);
        verify(activities).publish(any());
    }

    @Test
    void updateClonePassesTheUrls() {
        stubInstance();
        stubActiveRepo();
        when(dao.findById(REPO_ID)).thenReturn(gitRepo(7L));
        var form = new GitRepoUrlsForm();
        form.setHttp("https://git/team/repo.git");

        repo.updateClone(REPO_ID, form);

        verify(dao).updateCloneUrls(eq(REPO_ID), eq(null), eq("https://git/team/repo.git"), eq(null), any());
    }

    @Test
    void updateBasicRejectsAPathTakenByAnotherRepo() {
        when(dao.findById(REPO_ID)).thenReturn(gitRepo(7L));
        when(dao.existsByInstanceIdAndPath(eq(INSTANCE_ID), eq("team/other"), eq(REPO_ID))).thenReturn(true);
        var form = new GitRepoBasicForm();
        form.setName("repo");
        form.setPath("team/other");

        assertThatThrownBy(() -> repo.updateBasic(REPO_ID, form))
                .isInstanceOf(BusinessException.class);

        verify(dao, times(0)).updateBasic(any(), any(), any(), any(), any(), any());
    }

    @Test
    void updateBasicWritesThrough() {
        when(dao.findById(REPO_ID)).thenReturn(gitRepo(7L));
        when(dao.existsByInstanceIdAndPath(eq(INSTANCE_ID), eq("team/renamed"), eq(REPO_ID))).thenReturn(false);
        var form = new GitRepoBasicForm();
        form.setName("repo");
        form.setPath("team/renamed");
        form.setDescription("desc");

        repo.updateBasic(REPO_ID, form);

        verify(dao).updateBasic(eq(REPO_ID), eq("repo"), eq("team/renamed"), eq("desc"), eq(null), any());
    }

    @Test
    void updateCloneRejectsAnHttpUrlOutsideTheInstanceBase() {
        var instance = new GitInstancePO();
        instance.setId(INSTANCE_ID);
        instance.setBaseUrls(new GitInstanceBaseUrls(null, null, "http://gitea:3000", null, null));
        stubActiveRepo();
        when(gitInstanceDao.findById(INSTANCE_ID)).thenReturn(instance);
        when(dao.findById(REPO_ID)).thenReturn(gitRepo(7L));
        var form = new GitRepoUrlsForm();
        form.setHttp("https://evil.example.com/team/repo.git");

        assertThatThrownBy(() -> repo.updateClone(REPO_ID, form)).isInstanceOf(BusinessException.class);
        verify(dao, never()).updateCloneUrls(any(), any(), any(), any(), any());
    }

    @Test
    void updateCloneAcceptsAnHttpUrlUnderTheInstanceBase() {
        var instance = new GitInstancePO();
        instance.setId(INSTANCE_ID);
        instance.setBaseUrls(new GitInstanceBaseUrls(null, null, "http://gitea:3000", null, null));
        stubActiveRepo();
        when(gitInstanceDao.findById(INSTANCE_ID)).thenReturn(instance);
        when(dao.findById(REPO_ID)).thenReturn(gitRepo(7L));
        var form = new GitRepoUrlsForm();
        form.setHttp("http://gitea:3000/team/repo.git");

        repo.updateClone(REPO_ID, form);

        verify(dao).updateCloneUrls(eq(REPO_ID), any(), eq("http://gitea:3000/team/repo.git"), any(), any());
    }

    @Test
    void updateSourceAttrsPassesTheDerivedAttrsThrough() {
        when(dao.findById(REPO_ID)).thenReturn(gitRepo(7L));
        var form = new GitRepoSourceAttrsForm();
        form.setNamespacePath("group");

        repo.updateSourceAttrs(REPO_ID, form);

        verify(dao).updateSourceAttrs(eq(REPO_ID), any(), any());
    }

    @Test
    void patchArchivedWritesTheFlagAndPublishesAnArchivedEvent() {
        when(dao.findById(REPO_ID)).thenReturn(gitRepo(7L));
        when(dao.updateArchived(REPO_ID, true, auth)).thenReturn(1);

        repo.patchArchived(REPO_ID, true);

        verify(dao).updateArchived(eq(REPO_ID), eq(true), any());
        var event = capturedPublishedEvent();
        assertThat(event.eventType()).isEqualTo(ProjectActivityType.GIT_REPO_ARCHIVED);
        assertThat(event.data()).isInstanceOf(GitRepoArchivedData.class);
        assertThat(((GitRepoArchivedData) event.data()).repoPath()).isEqualTo("team/repo");
        assertThat(event.projectId()).isEqualTo(7L);
        assertThat(event.objectId()).isEqualTo(REPO_ID.toString());
        assertThat(event.objectLabel()).isEqualTo("team/repo");
    }

    @Test
    void patchArchivedFalseWritesTheFlagAndPublishesAnUnarchivedEvent() {
        when(dao.findById(REPO_ID)).thenReturn(gitRepo(7L));
        when(dao.updateArchived(REPO_ID, false, auth)).thenReturn(1);

        repo.patchArchived(REPO_ID, false);

        verify(dao).updateArchived(eq(REPO_ID), eq(false), any());
        var event = capturedPublishedEvent();
        assertThat(event.eventType()).isEqualTo(ProjectActivityType.GIT_REPO_UNARCHIVED);
        assertThat(event.data()).isInstanceOf(GitRepoUnarchivedData.class);
        assertThat(((GitRepoUnarchivedData) event.data()).repoPath()).isEqualTo("team/repo");
        assertThat(event.projectId()).isEqualTo(7L);
        assertThat(event.objectId()).isEqualTo(REPO_ID.toString());
        assertThat(event.objectLabel()).isEqualTo("team/repo");
    }

    @Test
    void patchArchivedRejectsCasConflictWithoutPublishing() {
        when(dao.findById(REPO_ID)).thenReturn(gitRepo(7L));
        when(dao.updateArchived(REPO_ID, true, auth)).thenReturn(0);

        assertBusinessFailure("CONSOLE_REPO_STATE_CONFLICT", () -> repo.patchArchived(REPO_ID, true));
        verifyNoInteractions(activities);
    }

    @Test
    void unlinkPublishesAndSoftDeletesWithoutRevokingCredentials() {
        when(dao.findById(REPO_ID)).thenReturn(gitRepo(7L));

        repo.unlink(REPO_ID);

        verify(activities).publish(any());
        verify(dao).deleteById(eq(REPO_ID), any());
    }

    @Test
    void unlinkPublishesUnlinkedEventBeforeSoftDelete() {
        when(dao.findById(REPO_ID)).thenReturn(gitRepo(7L));

        repo.unlink(REPO_ID);

        var event = capturedPublishedEvent();
        assertThat(event.eventType()).isEqualTo(ProjectActivityType.GIT_REPO_UNLINKED);
        assertThat(event.data()).isInstanceOf(GitRepoUnlinkedData.class);
        assertThat(((GitRepoUnlinkedData) event.data()).repoPath()).isEqualTo("team/repo");

        InOrder order = inOrder(activities, dao);
        order.verify(activities).publish(any());
        order.verify(dao).deleteById(eq(REPO_ID), any());
    }

    @Test
    void unlinkAllowsArchivedRepo() {
        var po = gitRepo(7L);
        po.setArchived(true);
        when(dao.findById(REPO_ID)).thenReturn(po);

        repo.unlink(REPO_ID);

        verify(activities).publish(any());
        verify(dao).deleteById(eq(REPO_ID), any());
    }

    private void stubCreation() {
        stubInstance();
        when(dao.existsByInstanceIdAndPath(any(), any(), any())).thenReturn(false);
        doAnswer(inv -> {
            inv.<GitRepoPO>getArgument(0).setId(REPO_ID);
            return 1;
        }).when(dao).insert(any(GitRepoPO.class));
    }

    private GitRepoPO createWithSshKey(String privateKey) {
        var form = createForm();
        var ssh = new GitRepoSshKeyCredentialInput();
        ssh.setPrivateKey(SecretString.of(privateKey));
        form.setSshKeyCredential(ssh);
        return repo.create(7L, form);
    }

    @Test
    void createRejectsAnInvalidPrivateKey() {
        assertThatThrownBy(() -> createWithSshKey("garbage")).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> createWithSshKey("-----BEGIN RSA PRIVATE KEY-----"))
                .isInstanceOf(BusinessException.class);
        verifyNoInteractions(cipher);
    }

    @Test
    void createReadsRsaKeyType() throws CryptoException {
        stubCreation();
        when(cipher.encryptUtf8(anyString(), eq("git-repo"))).thenReturn(PAYLOAD);
        var type = createWithSshKey(rsaPemKey()).getSshKeyCredential().type();
        assertThat(type).isEqualTo(SshKeyAlgorithm.RSA);
        assertThat(type.name()).isEqualTo("RSA");
    }

    @Test
    void createReadsEcKeyType() throws CryptoException {
        stubCreation();
        when(cipher.encryptUtf8(anyString(), eq("git-repo"))).thenReturn(PAYLOAD);
        var type = createWithSshKey(ecPemKey()).getSshKeyCredential().type();
        assertThat(type).isEqualTo(SshKeyAlgorithm.ECDSA);
        assertThat(type.name()).isEqualTo("ECDSA");
    }

    @Test
    void createReadsEd25519PemKeyType() throws CryptoException {
        stubCreation();
        when(cipher.encryptUtf8(anyString(), eq("git-repo"))).thenReturn(PAYLOAD);
        var type = createWithSshKey(ed25519PemKey()).getSshKeyCredential().type();
        assertThat(type).isEqualTo(SshKeyAlgorithm.ED25519);
        assertThat(type.name()).isEqualTo("ED25519");
    }

    @Test
    void createReadsEd25519OpenSshKeyType() throws CryptoException {
        stubCreation();
        when(cipher.encryptUtf8(anyString(), eq("git-repo"))).thenReturn(PAYLOAD);
        var type = createWithSshKey(OPENSSH_KEY).getSshKeyCredential().type();
        assertThat(type).isEqualTo(SshKeyAlgorithm.ED25519);
        assertThat(type.name()).isEqualTo("ED25519");
    }

    @Test
    void createReadsTheKeyTypeFromAnEncryptedOpenSshKey() throws CryptoException {
        stubCreation();
        when(cipher.encryptUtf8(anyString(), eq("git-repo"))).thenReturn(PAYLOAD);
        var form = createForm();
        var ssh = new GitRepoSshKeyCredentialInput();
        ssh.setPrivateKey(SecretString.of(ENCRYPTED_OPENSSH_KEY));
        ssh.setPassphrase(SecretString.of(ENCRYPTED_OPENSSH_PASSPHRASE));
        form.setSshKeyCredential(ssh);

        var type = repo.create(7L, form).getSshKeyCredential().type();
        assertThat(type).isEqualTo(SshKeyAlgorithm.ED25519);
        assertThat(type.name()).isEqualTo("ED25519");
    }

    @Test
    void createRejectsAnEncryptedOpenSshKeyWithoutPassphrase() {
        var form = createForm();
        var ssh = new GitRepoSshKeyCredentialInput();
        ssh.setPrivateKey(SecretString.of(ENCRYPTED_OPENSSH_KEY));
        form.setSshKeyCredential(ssh);

        assertThatThrownBy(() -> repo.create(7L, form)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(cipher);
    }

    private static String rsaPemKey() {
        try {
            var generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return pkcs8Pem(generator.generateKeyPair().getPrivate());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String ecPemKey() {
        try {
            var generator = KeyPairGenerator.getInstance("EC");
            generator.initialize(new ECGenParameterSpec("secp256r1"));
            return pkcs8Pem(generator.generateKeyPair().getPrivate());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String ed25519PemKey() {
        try {
            var generator = KeyPairGenerator.getInstance("Ed25519");
            return pkcs8Pem(generator.generateKeyPair().getPrivate());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String pkcs8Pem(PrivateKey privateKey) throws IOException {
        var out = new StringWriter();
        try (var writer = new PemWriter(out)) {
            writer.writeObject(new JcaMiscPEMGenerator(privateKey));
        }
        return out.toString();
    }


    @Test
    void createEncryptsTheSshKeyCredentialAndItsPassphrase() throws CryptoException {
        stubCreation();
        when(cipher.encryptUtf8(SSH_KEY, "git-repo")).thenReturn(PAYLOAD);
        when(cipher.encryptUtf8("passphrase", "git-repo")).thenReturn(PASSPHRASE_PAYLOAD);
        var form = createForm();
        var ssh = new GitRepoSshKeyCredentialInput();
        ssh.setPrivateKey(SecretString.of(SSH_KEY));
        ssh.setPassphrase(SecretString.of("passphrase"));
        form.setSshKeyCredential(ssh);

        var po = repo.create(7L, form);

        assertThat(po.getSshKeyCredential().keyRef()).isEqualTo(KEY);
        assertThat(po.getSshKeyCredential().privateKey()).isEqualTo(BLOB);
        assertThat(po.getSshKeyCredential().passphrase()).isEqualTo(PASSPHRASE_BLOB);
    }

    @Test
    void createEncryptsThePasswordCredential() throws CryptoException {
        stubCreation();
        when(cipher.encryptUtf8("s3cret", "git-repo")).thenReturn(PAYLOAD);
        var form = createForm();
        var issuedAt = Instant.parse("2026-01-01T00:00:00Z");
        var expiresAt = Instant.parse("2027-01-01T00:00:00Z");
        var password = new GitRepoPasswordCredentialInput();
        password.setUsername("bot");
        password.setPassword(SecretString.of("s3cret"));
        password.setIssuedAt(issuedAt);
        password.setExpiresAt(expiresAt);
        form.setPasswordCredential(password);

        var po = repo.create(7L, form);

        assertThat(po.getPasswordCredential().keyRef()).isEqualTo(KEY);
        assertThat(po.getPasswordCredential().username()).isEqualTo("bot");
        assertThat(po.getPasswordCredential().password()).isEqualTo(BLOB);
        assertThat(po.getPasswordCredential().issuedAt()).isEqualTo(issuedAt);
        assertThat(po.getPasswordCredential().expiresAt()).isEqualTo(expiresAt);
    }

    @Test
    void createWithoutCredentialsStoresNoCredentials() {
        stubCreation();

        var po = repo.create(7L, createForm());

        assertThat(po.getSshKeyCredential()).isNull();
        assertThat(po.getPasswordCredential()).isNull();
        verifyNoInteractions(cipher);
    }

    @Test
    void setSshCredentialWritesOnlyTheSshColumn() throws CryptoException {
        var password = new PasswordCredential(OTHER_KEY, "bot", BLOB);
        var existing = gitRepo(7L);
        existing.setPasswordCredential(password);
        stubActiveRepo();
        when(dao.findById(REPO_ID)).thenReturn(existing);
        when(cipher.encryptUtf8(SSH_KEY, "git-repo")).thenReturn(PAYLOAD);
        var input = new GitRepoSshKeyCredentialInput();
        input.setPrivateKey(SecretString.of(SSH_KEY));

        repo.setSshCredential(REPO_ID, input);

        var captor = ArgumentCaptor.forClass(SshKeyCredential.class);
        verify(dao).updateSshCredential(eq(REPO_ID), captor.capture(), any());
        verify(dao, never()).updatePasswordCredential(any(), any(), any());
        assertThat(captor.getValue().keyRef()).isEqualTo(KEY);
        assertThat(captor.getValue().privateKey()).isEqualTo(BLOB);
        assertThat(password.keyRef()).isEqualTo(OTHER_KEY);
    }

    @Test
    void clearSshCredentialWritesOnlyTheSshColumn() {
        var existing = gitRepo(7L);
        existing.setSshKeyCredential(new SshKeyCredential(KEY, BLOB, null, SshKeyAlgorithm.RSA));
        existing.setPasswordCredential(new PasswordCredential(OTHER_KEY, "bot", BLOB));
        stubActiveRepo();
        when(dao.findById(REPO_ID)).thenReturn(existing);

        repo.clearSshCredential(REPO_ID);

        verify(dao).updateSshCredential(eq(REPO_ID), isNull(), any());
        verify(dao, never()).updatePasswordCredential(any(), any(), any());
    }

    @Test
    void setPasswordCredentialWritesOnlyThePasswordColumn() throws CryptoException {
        var ssh = new SshKeyCredential(OTHER_KEY, BLOB, null, SshKeyAlgorithm.RSA);
        var existing = gitRepo(7L);
        existing.setSshKeyCredential(ssh);
        stubActiveRepo();
        when(dao.findById(REPO_ID)).thenReturn(existing);
        when(cipher.encryptUtf8("s3cret", "git-repo")).thenReturn(PAYLOAD);
        var issuedAt = Instant.parse("2026-01-01T00:00:00Z");
        var expiresAt = Instant.parse("2027-01-01T00:00:00Z");
        var input = new GitRepoPasswordCredentialInput();
        input.setUsername("bot");
        input.setPassword(SecretString.of("s3cret"));
        input.setIssuedAt(issuedAt);
        input.setExpiresAt(expiresAt);

        repo.setPasswordCredential(REPO_ID, input);

        var captor = ArgumentCaptor.forClass(PasswordCredential.class);
        verify(dao).updatePasswordCredential(eq(REPO_ID), captor.capture(), any());
        verify(dao, never()).updateSshCredential(any(), any(), any());
        assertThat(captor.getValue().keyRef()).isEqualTo(KEY);
        assertThat(captor.getValue().username()).isEqualTo("bot");
        assertThat(captor.getValue().issuedAt()).isEqualTo(issuedAt);
        assertThat(captor.getValue().expiresAt()).isEqualTo(expiresAt);
        assertThat(ssh.keyRef()).isEqualTo(OTHER_KEY);
    }

    @Test
    void clearPasswordCredentialWritesOnlyThePasswordColumn() {
        var existing = gitRepo(7L);
        existing.setSshKeyCredential(new SshKeyCredential(OTHER_KEY, BLOB, null, SshKeyAlgorithm.RSA));
        existing.setPasswordCredential(new PasswordCredential(KEY, "bot", BLOB));
        stubActiveRepo();
        when(dao.findById(REPO_ID)).thenReturn(existing);

        repo.clearPasswordCredential(REPO_ID);

        verify(dao).updatePasswordCredential(eq(REPO_ID), isNull(), any());
        verify(dao, never()).updateSshCredential(any(), any(), any());
    }
}
