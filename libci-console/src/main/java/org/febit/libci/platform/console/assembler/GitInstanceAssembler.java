/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.febit.lang.protocol.Page;
import org.febit.lang.util.Lists;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.console.config.SiteProps;
import org.febit.libci.platform.console.model.aware.GitInstanceAware;
import org.febit.libci.platform.console.model.git.GitInstanceAdminVO;
import org.febit.libci.platform.console.model.git.GitInstanceVO;
import org.febit.libci.platform.console.model.lite.GitInstanceLiteVO;
import org.febit.libci.platform.console.repository.dao.GitInstanceDao;
import org.febit.libci.platform.jmodel.po.GitInstancePO;

import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.List;

@Service
public class GitInstanceAssembler {

    private final LiteAssembler<GitInstanceAware, Long, GitInstancePO, GitInstanceLiteVO> delegate;
    private final SiteProps siteProps;

    public GitInstanceAssembler(GitInstanceDao gitInstanceDao, SiteProps siteProps) {
        this.siteProps = siteProps;
        this.delegate = LiteAssembler.<GitInstanceAware, Long, GitInstancePO, GitInstanceLiteVO>builder()
                .idExtractor(GitInstanceAware::getInstanceId)
                .liteSetter(GitInstanceAware::setInstance)
                .lister(gitInstanceDao::listByIds)
                .toLite(GitInstanceLiteVO::of)
                .keyOf(GitInstancePO::getId)
                .build();
    }

    public void fill(@Nullable GitInstanceAware aware) {
        delegate.fill(aware);
    }

    public void fillAll(@Nullable Collection<? extends GitInstanceAware> collection) {
        delegate.fillAll(collection);
    }

    public GitInstanceVO vo(GitInstancePO po) {
        return GitInstanceVO.of(po);
    }

    public List<GitInstanceVO> vo(List<GitInstancePO> pos) {
        return Lists.collect(pos, GitInstanceVO::of);
    }

    public Page<GitInstanceVO> vo(Page<GitInstancePO> page) {
        return page.map(GitInstanceVO::of);
    }

    public GitInstanceAdminVO adminVO(GitInstancePO po) {
        return GitInstanceAdminVO.of(po, siteProps.oauthRedirectUri(po.getKind()));
    }

    public List<GitInstanceAdminVO> adminVO(List<GitInstancePO> pos) {
        return Lists.collect(pos, po -> GitInstanceAdminVO.of(po, siteProps.oauthRedirectUri(po.getKind())));
    }

    public Page<GitInstanceAdminVO> adminVO(Page<GitInstancePO> page) {
        return page.map(po -> GitInstanceAdminVO.of(po, siteProps.oauthRedirectUri(po.getKind())));
    }

    public GitInstanceLiteVO liteVO(GitInstancePO po) {
        return GitInstanceLiteVO.of(po);
    }

    public List<GitInstanceLiteVO> liteVO(List<GitInstancePO> pos) {
        return Lists.collect(pos, GitInstanceLiteVO::of);
    }

    public Page<GitInstanceLiteVO> liteVO(Page<GitInstancePO> page) {
        return page.map(GitInstanceLiteVO::of);
    }
}
