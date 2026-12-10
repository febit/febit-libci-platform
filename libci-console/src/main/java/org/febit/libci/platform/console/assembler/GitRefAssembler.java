/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.febit.lang.util.Lists;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.console.model.ref.GitRefVO;
import org.febit.libci.platform.jmodel.po.GitRefPO;

import java.util.List;

@Service
@lombok.RequiredArgsConstructor
public class GitRefAssembler {

    private final GitCommitAssembler gitCommitAssembler;

    public GitRefVO vo(GitRefPO po) {
        var vo = GitRefVO.of(po);
        fillAll(List.of(vo));
        return vo;
    }

    public List<GitRefVO> vo(List<GitRefPO> pos) {
        var vos = Lists.collect(pos, GitRefVO::of);
        fillAll(vos);
        return vos;
    }

    private void fillAll(List<GitRefVO> vos) {
        if (vos.isEmpty()) {
            return;
        }
        gitCommitAssembler.fillAll(vos);
    }
}
