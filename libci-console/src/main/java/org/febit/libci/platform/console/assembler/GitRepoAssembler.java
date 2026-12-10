/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.febit.lang.protocol.Page;
import org.febit.lang.util.Lists;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.console.model.aware.GitRepoAware;
import org.febit.libci.platform.console.model.credential.PasswordCredentialVO;
import org.febit.libci.platform.console.model.credential.SshKeyCredentialVO;
import org.febit.libci.platform.console.model.git.GitRepoAdminVO;
import org.febit.libci.platform.console.model.git.GitRepoBasicVO;
import org.febit.libci.platform.console.model.git.GitRepoSourceAttrsVO;
import org.febit.libci.platform.console.model.git.GitRepoUrlsVO;
import org.febit.libci.platform.console.model.git.GitRepoVO;
import org.febit.libci.platform.console.model.lite.GitRepoLiteVO;
import org.febit.libci.platform.console.repository.dao.GitRepoDao;
import org.febit.libci.platform.jmodel.po.GitRepoPO;

import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.List;

@Service
public class GitRepoAssembler {

    private final GitInstanceAssembler gitRepoInstanceAssembler;
    private final ProjectAssembler projectAssembler;
    private final LiteAssembler<GitRepoAware, Long, GitRepoPO, GitRepoLiteVO> delegate;

    public GitRepoAssembler(
            GitRepoDao gitRepoDao,
            GitInstanceAssembler gitRepoInstanceAssembler,
            ProjectAssembler projectAssembler
    ) {
        this.gitRepoInstanceAssembler = gitRepoInstanceAssembler;
        this.projectAssembler = projectAssembler;
        this.delegate = LiteAssembler.<GitRepoAware, Long, GitRepoPO, GitRepoLiteVO>builder()
                .idExtractor(GitRepoAware::getGitRepoId)
                .liteSetter(GitRepoAware::setGitRepo)
                .lister(gitRepoDao::listByIds)
                .toLite(GitRepoLiteVO::of)
                .keyOf(GitRepoPO::getId)
                .postProcess(gitRepoInstanceAssembler::fillAll)
                .build();
    }

    public void fill(@Nullable GitRepoAware aware) {
        delegate.fill(aware);
    }

    public void fillAll(@Nullable Collection<? extends GitRepoAware> collection) {
        delegate.fillAll(collection);
    }

    public GitRepoVO vo(GitRepoPO po) {
        var vo = GitRepoVO.of(po);
        gitRepoInstanceAssembler.fill(vo);
        projectAssembler.fill(vo);
        return vo;
    }

    public GitRepoBasicVO basicVO(GitRepoPO po) {
        return GitRepoBasicVO.of(po);
    }

    public GitRepoSourceAttrsVO sourceAttrsVO(GitRepoPO po) {
        return GitRepoSourceAttrsVO.of(po);
    }

    public GitRepoUrlsVO urlsVO(GitRepoPO po) {
        return GitRepoUrlsVO.of(po);
    }

    @Nullable
    public SshKeyCredentialVO sshCredentialVO(GitRepoPO po) {
        var ssh = po.getSshKeyCredential();
        return ssh != null ? SshKeyCredentialVO.of(ssh.type()) : null;
    }

    @Nullable
    public PasswordCredentialVO passwordCredentialVO(GitRepoPO po) {
        var pw = po.getPasswordCredential();
        return pw != null ? PasswordCredentialVO.of(pw.username(), pw.issuedAt(), pw.expiresAt()) : null;
    }

    public List<GitRepoVO> vo(List<GitRepoPO> pos) {
        var vos = Lists.collect(pos, GitRepoVO::of);
        gitRepoInstanceAssembler.fillAll(vos);
        projectAssembler.fillAll(vos);
        return vos;
    }

    public Page<GitRepoVO> vo(Page<GitRepoPO> page) {
        var result = page.map(GitRepoVO::of);
        gitRepoInstanceAssembler.fillAll(result.getRows());
        projectAssembler.fillAll(result.getRows());
        return result;
    }

    public GitRepoLiteVO liteVO(GitRepoPO po) {
        var vo = GitRepoLiteVO.of(po);
        gitRepoInstanceAssembler.fill(vo);
        return vo;
    }

    public List<GitRepoLiteVO> liteVO(List<GitRepoPO> pos) {
        var vos = Lists.collect(pos, GitRepoLiteVO::of);
        gitRepoInstanceAssembler.fillAll(vos);
        return vos;
    }

    public Page<GitRepoLiteVO> liteVO(Page<GitRepoPO> page) {
        var result = page.map(GitRepoLiteVO::of);
        gitRepoInstanceAssembler.fillAll(result.getRows());
        return result;
    }

    public GitRepoAdminVO adminVO(GitRepoPO po) {
        var vo = GitRepoAdminVO.of(po);
        gitRepoInstanceAssembler.fill(vo);
        projectAssembler.fill(vo);
        return vo;
    }

    public List<GitRepoAdminVO> adminVO(List<GitRepoPO> pos) {
        var vos = Lists.collect(pos, GitRepoAdminVO::of);
        gitRepoInstanceAssembler.fillAll(vos);
        projectAssembler.fillAll(vos);
        return vos;
    }

    public Page<GitRepoAdminVO> adminVO(Page<GitRepoPO> page) {
        var result = page.map(GitRepoAdminVO::of);
        gitRepoInstanceAssembler.fillAll(result.getRows());
        projectAssembler.fillAll(result.getRows());
        return result;
    }
}
