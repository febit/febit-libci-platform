/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.febit.boot.util.Errors;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.febit.lang.util.Maps;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import org.febit.libci.platform.common.activity.Activities;
import org.febit.libci.platform.common.crypto.CryptoException;
import org.febit.libci.platform.common.crypto.StoredValueCipher;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.ci.CiOption;
import org.febit.libci.platform.common.domain.common.PasswordCredential;
import org.febit.libci.platform.common.domain.common.SshKeyCredential;
import org.febit.libci.platform.common.domain.crypto.CipherPayload;
import org.febit.libci.platform.common.domain.git.GitRepoSourceAttrs;
import org.febit.libci.platform.common.domain.operation.ObjectRef;
import org.febit.libci.platform.console.model.activity.data.GitRepoArchivedData;
import org.febit.libci.platform.console.model.activity.data.GitRepoLinkedData;
import org.febit.libci.platform.console.model.activity.data.GitRepoUnarchivedData;
import org.febit.libci.platform.console.model.activity.data.GitRepoUnlinkedData;
import org.febit.libci.platform.console.model.git.*;
import org.febit.libci.platform.console.repository.dao.GitInstanceDao;
import org.febit.libci.platform.console.repository.dao.GitRepoDao;
import org.febit.libci.platform.console.util.ConsoleErrors;
import org.febit.libci.platform.console.util.SshKeyCodec;
import org.febit.libci.platform.jmodel.po.GitInstancePO;
import org.febit.libci.platform.jmodel.po.GitRepoPO;

import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import static org.febit.lang.util.Defaults.nvl;

@Repository
@lombok.RequiredArgsConstructor
public class GitRepoRepo {

    private static final String CIPHER_KEY_ID = "git-repo";

    private static final String DEFAULT_BRANCH = CiOption.Defaults.BRANCH;

    private final AppAuth auth;
    private final GitRepoDao dao;
    private final GitInstanceDao gitInstanceDao;
    private final Activities activities;
    private final StoredValueCipher cipher;

    private static void assertUrlsMatchInstance(
            @Nullable String urlHttp,
            @Nullable String urlHttps,
            GitInstancePO instance
    ) {
        var baseUrls = instance.getBaseUrls();
        assertUrlMatchesInstance(urlHttp, baseUrls.repoHttp(), "HTTP repository URL");
        assertUrlMatchesInstance(urlHttps, baseUrls.repoHttps(), "HTTPS repository URL");
    }

    private static void assertUrlMatchesInstance(
            @Nullable String url,
            @Nullable String baseUrl,
            String field
    ) {
        if (url == null || url.isBlank() || baseUrl == null || baseUrl.isBlank()) {
            return;
        }
        var normalizedBase = baseUrl.endsWith("/") ? baseUrl : baseUrl + "/";
        if (!url.startsWith(normalizedBase)) {
            throw Errors.BAD_REQUEST.exception("The {0} must start with the instance's repository URL base", field);
        }
    }

    private static GitRepoSourceAttrs extraAttrsOf(@Nullable GitRepoSourceAttrsForm src) {
        if (src == null) {
            return new GitRepoSourceAttrs();
        }
        var attrs = new GitRepoSourceAttrs();
        attrs.setRepoId(src.getRepoId());
        attrs.setNamespaceId(src.getNamespaceId());
        attrs.setNamespacePath(src.getNamespacePath());
        attrs.setRootNamespaceId(src.getRootNamespaceId());
        attrs.setRootNamespacePath(src.getRootNamespacePath());
        attrs.setOrgId(src.getOrgId());
        attrs.setOrgPath(src.getOrgPath());
        attrs.setHomeUrl(src.getHomeUrl());
        return attrs;
    }

    @Nullable
    public String findNameById(Long id) {
        return dao.findNameById(id);
    }

    public GitRepoPO require(Long id) {
        var po = dao.findById(id);
        Errors.NOT_FOUND.whenNull(po, "Git-repo not found: {0}", id);
        assert po != null;
        return po;
    }

    @Nullable
    public Long findProjectIdById(Long id) {
        return dao.findProjectIdById(id);
    }

    public void requireNotArchived(@Nullable Long id) {
        var po = id == null ? null : dao.findActiveById(id);
        ConsoleErrors.CONSOLE_REPO_NOT_FOUND.whenNull(po, "Git repo not found: {0}", id);
        assert po != null;
        ConsoleErrors.CONSOLE_REPO_ARCHIVED.whenFalse(!po.getArchived(), "Git repo archived: {0}", id);
    }

    public void requireArchived(@Nullable Long id) {
        var po = id == null ? null : dao.findActiveById(id);
        ConsoleErrors.CONSOLE_REPO_NOT_FOUND.whenNull(po, "Git repo not found: {0}", id);
        assert po != null;
        ConsoleErrors.CONSOLE_REPO_STATE_CONFLICT.whenFalse(po.getArchived(), "Git repo not archived: {0}", id);
    }

    public Map<Long, Long> findProjectIdsByIds(Collection<Long> ids) {
        return Maps.mapping(dao.listByIds(ids), GitRepoPO::getId, GitRepoPO::getProjectId);
    }

    public Page<GitRepoPO> search(Pagination page, GitRepoFilter form) {
        return dao.page(page, form);
    }

    public Page<GitRepoPO> search(Pagination page, GitRepoAdminFilter form) {
        return dao.page(page, form);
    }

    public List<GitRepoPO> list(GitRepoFilter form) {
        return dao.listBy(form);
    }

    public long countBy(GitRepoFilter form) {
        return dao.countBy(form);
    }

    /**
     * Mirrors unique index {@code uk_git_repo_instance_id_path}: path is unique per instance, not per project.
     */
    private void assertPathAbsent(Long instanceId, String path, @Nullable Long exceptId) {
        ConsoleErrors.CONSOLE_REPO_ALREADY_BOUND.whenFalse(
                !dao.existsByInstanceIdAndPath(instanceId, path, exceptId),
                "Git repo path already bound: {0}", path
        );
    }

    @Transactional(rollbackFor = Exception.class)
    public GitRepoPO create(Long projectId, GitRepoCreateForm form) {

        var instanceId = form.getInstanceId();
        var instance = gitInstanceDao.findById(instanceId);
        Errors.NOT_FOUND.whenNull(instance, "Git-instance not found: {0}", instanceId);
        assert instance != null;

        assertPathAbsent(instanceId, form.getPath(), null);
        assertUrlsMatchInstance(form.getUrlHttp(), form.getUrlHttps(), instance);

        var po = new GitRepoPO();
        po.setProjectId(projectId);
        po.setInstanceId(form.getInstanceId());
        po.setName(form.getName());
        po.setPath(form.getPath());
        po.setSourceAttrs(extraAttrsOf(form.getSourceAttrs()));
        po.setUrlSsh(form.getUrlSsh());
        po.setUrlHttp(form.getUrlHttp());
        po.setUrlHttps(form.getUrlHttps());
        po.setDescription(nvl(form.getDescription(), ""));
        po.setArchived(false);
        po.setDefaultBranch(DEFAULT_BRANCH);

        applyCreateCredentials(po, form.getSshKeyCredential(), form.getPasswordCredential());

        po.created(auth);
        dao.insert(po);

        activities.publish(GitRepoLinkedData.builder()
                .repoPath(po.getPath())
                .instance(instance.getName())
                .toEvent(projectId, ObjectRef.of(po.getId(), po.getPath()))
        );
        return po;
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateBasic(Long id, GitRepoBasicForm form) {
        var po = require(id);
        assertPathAbsent(po.getInstanceId(), form.getPath(), id);
        dao.updateBasic(id, form.getName(), form.getPath(), form.getDescription(), form.getCmdbUid(), auth);
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateClone(Long id, GitRepoUrlsForm form) {
        requireNotArchived(id);
        var po = require(id);
        var instance = gitInstanceDao.findById(po.getInstanceId());
        Errors.NOT_FOUND.whenNull(instance, "Git-instance not found: {0}", po.getInstanceId());
        assert instance != null;
        assertUrlsMatchInstance(form.getHttp(), form.getHttps(), instance);

        dao.updateCloneUrls(id, form.getSsh(), form.getHttp(), form.getHttps(), auth);
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateSourceAttrs(Long id, GitRepoSourceAttrsForm form) {
        require(id);
        dao.updateSourceAttrs(id, extraAttrsOf(form), auth);
    }

    @Transactional(rollbackFor = Exception.class)
    public void setSshCredential(Long id, GitRepoSshKeyCredentialInput input) {
        requireNotArchived(id);
        require(id);
        dao.updateSshCredential(id, sshCredential(input), auth);
    }

    @Transactional(rollbackFor = Exception.class)
    public void clearSshCredential(Long id) {
        requireNotArchived(id);
        require(id);
        dao.updateSshCredential(id, null, auth);
    }

    @Transactional(rollbackFor = Exception.class)
    public void setPasswordCredential(Long id, GitRepoPasswordCredentialInput input) {
        requireNotArchived(id);
        require(id);
        dao.updatePasswordCredential(id, passwordCredential(input), auth);
    }

    @Transactional(rollbackFor = Exception.class)
    public void clearPasswordCredential(Long id) {
        requireNotArchived(id);
        require(id);
        dao.updatePasswordCredential(id, null, auth);
    }

    @Transactional(rollbackFor = Exception.class)
    public void patchArchived(Long id, boolean archived) {
        var po = require(id);
        var updated = dao.updateArchived(id, archived, auth);
        ConsoleErrors.CONSOLE_REPO_STATE_CONFLICT.whenFalse(updated > 0, "Git repo state conflict: {0}", id);
        activities.publish(archived
                ? GitRepoArchivedData.builder().repoPath(po.getPath())
                .toEvent(po.getProjectId(), ObjectRef.of(po.getId(), po.getPath()))
                : GitRepoUnarchivedData.builder().repoPath(po.getPath())
                .toEvent(po.getProjectId(), ObjectRef.of(po.getId(), po.getPath()))
        );
    }

    @Transactional(rollbackFor = Exception.class)
    public void unlink(Long id) {
        var po = require(id);
        activities.publish(GitRepoUnlinkedData.builder()
                .repoPath(po.getPath())
                .toEvent(po.getProjectId(), ObjectRef.of(po.getId().toString(), po.getPath()))
        );
        dao.deleteById(id, auth);
    }

    private void applyCreateCredentials(
            GitRepoPO po,
            @Nullable GitRepoSshKeyCredentialInput ssh,
            @Nullable GitRepoPasswordCredentialInput password
    ) {
        if (ssh != null) {
            po.setSshKeyCredential(sshCredential(ssh));
        }
        if (password != null) {
            po.setPasswordCredential(passwordCredential(password));
        }
    }

    private SshKeyCredential sshCredential(GitRepoSshKeyCredentialInput ssh) {
        var passphrase = ssh.getPassphrase();
        var keyType = SshKeyCodec.parseKeyType(ssh.getPrivateKey(), passphrase);
        var priv = encryptUtf8(ssh.getPrivateKey().reveal());
        var pass = passphrase != null ? encryptUtf8(passphrase.reveal()) : null;
        return new SshKeyCredential(
                priv.keyRef(),
                priv.blob(),
                pass != null ? pass.blob() : null,
                keyType
        );
    }

    private PasswordCredential passwordCredential(GitRepoPasswordCredentialInput input) {
        var pw = encryptUtf8(input.getPassword().reveal());
        return new PasswordCredential(
                pw.keyRef(), input.getUsername(), pw.blob(), input.getIssuedAt(), input.getExpiresAt()
        );
    }

    private CipherPayload encryptUtf8(String plaintext) {
        try {
            return cipher.encryptUtf8(plaintext, CIPHER_KEY_ID);
        } catch (CryptoException e) {
            throw new IllegalStateException("Failed to encrypt git-repo credential", e);
        }
    }
}
