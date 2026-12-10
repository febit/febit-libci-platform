/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.febit.lang.protocol.Page;
import org.febit.lang.util.Lists;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.credential.CredentialUsage;
import org.febit.libci.platform.console.model.credential.IssuedCredentialVO;
import org.febit.libci.platform.console.model.iam.IssuedCredentialAdminVO;
import org.febit.libci.platform.jmodel.po.IssuedCredentialPO;

import java.util.Collection;
import java.util.List;
import java.util.Map;

@Service
@lombok.RequiredArgsConstructor
public class IssuedCredentialAssembler {

    private final ProjectAssembler projectAssembler;
    private final GitRepoAssembler gitRepoAssembler;
    private final RunnerAssembler runnerAssembler;

    public IssuedCredentialAdminVO adminVO(IssuedCredentialPO po) {
        var vo = IssuedCredentialAdminVO.of(po);
        fillEntities(List.of(vo));
        return vo;
    }

    public List<IssuedCredentialAdminVO> adminVO(List<IssuedCredentialPO> pos) {
        var vos = Lists.collect(pos, IssuedCredentialAdminVO::of);
        fillEntities(vos);
        return vos;
    }

    public Page<IssuedCredentialAdminVO> adminVO(Page<IssuedCredentialPO> page, Map<Long, CredentialUsage> usage) {
        var result = page.map(po -> IssuedCredentialAdminVO.of(po, usage.get(po.getId())));
        fillEntities(result.getRows());
        return result;
    }

    private void fillEntities(Collection<IssuedCredentialAdminVO> rows) {
        projectAssembler.fillAll(rows);
        gitRepoAssembler.fillAll(rows);
        runnerAssembler.fillAll(rows);
    }

    public IssuedCredentialVO vo(IssuedCredentialPO po) {
        return IssuedCredentialVO.of(po);
    }

    public List<IssuedCredentialVO> vo(List<IssuedCredentialPO> pos) {
        return Lists.collect(pos, IssuedCredentialVO::of);
    }
}
