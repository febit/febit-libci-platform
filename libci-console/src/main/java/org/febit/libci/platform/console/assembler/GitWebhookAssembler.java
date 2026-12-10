/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.febit.lang.protocol.Page;
import org.febit.lang.util.Lists;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.domain.auth.GitWebhookToken;
import org.febit.libci.platform.console.config.SiteProps;
import org.febit.libci.platform.console.model.git.GitWebhookAdminVO;
import org.febit.libci.platform.console.model.git.GitWebhookConfigVO;
import org.febit.libci.platform.console.model.git.GitWebhookTokenVO;
import org.febit.libci.platform.console.model.git.GitWebhookVO;
import org.febit.libci.platform.jmodel.po.GitWebhookPO;

import java.util.Collection;
import java.util.List;

@Service
@lombok.RequiredArgsConstructor
public class GitWebhookAssembler {

    private final SiteProps siteProps;

    public void fill(GitWebhookVO vo) {
        vo.setUrl(siteProps.webhookUrl());
    }

    public void fillAll(Collection<? extends GitWebhookVO> vos) {
        vos.forEach(this::fill);
    }

    public GitWebhookVO vo(GitWebhookPO po) {
        var vo = GitWebhookVO.of(po);
        fill(vo);
        return vo;
    }

    public GitWebhookConfigVO configVO(GitWebhookPO po) {
        return GitWebhookConfigVO.of(po);
    }

    public GitWebhookTokenVO tokenVO(GitWebhookToken token) {
        var vo = new GitWebhookTokenVO();
        vo.setUrl(siteProps.webhookUrl());
        vo.setToken(token.token());
        vo.setTokenExpiresAt(token.tokenExpiresAt());
        return vo;
    }

    public List<GitWebhookVO> vo(List<GitWebhookPO> pos) {
        var vos = Lists.collect(pos, GitWebhookVO::of);
        fillAll(vos);
        return vos;
    }

    public GitWebhookAdminVO adminVO(GitWebhookPO po) {
        var vo = GitWebhookAdminVO.of(po);
        fill(vo);
        return vo;
    }

    public List<GitWebhookAdminVO> adminVO(List<GitWebhookPO> pos) {
        var vos = Lists.collect(pos, GitWebhookAdminVO::of);
        fillAll(vos);
        return vos;
    }

    public Page<GitWebhookAdminVO> adminVO(Page<GitWebhookPO> page) {
        var result = page.map(GitWebhookAdminVO::of);
        fillAll(result.getRows());
        return result;
    }
}
