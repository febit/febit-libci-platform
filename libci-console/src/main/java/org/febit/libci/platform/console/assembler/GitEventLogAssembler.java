/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.febit.lang.util.Lists;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.console.model.KeysetPage;
import org.febit.libci.platform.console.model.git.GitEventLogVO;
import org.febit.libci.platform.jmodel.po.GitEventLogPO;

import java.util.List;
import java.util.UUID;

@Service
@lombok.RequiredArgsConstructor
public class GitEventLogAssembler {

    private final GitEventLogPipelineAssembler pipelineAssembler;

    public GitEventLogVO vo(GitEventLogPO po) {
        var vo = GitEventLogVO.of(po);
        fillAll(List.of(vo));
        return vo;
    }

    public List<GitEventLogVO> vo(List<GitEventLogPO> pos) {
        var vos = Lists.collect(pos, GitEventLogVO::of);
        fillAll(vos);
        return vos;
    }

    public KeysetPage<GitEventLogVO, UUID> vo(KeysetPage<GitEventLogPO, UUID> page) {
        return new KeysetPage<>(vo(page.rows()), page.nextAfter());
    }

    private void fillAll(List<GitEventLogVO> vos) {
        if (vos.isEmpty()) {
            return;
        }
        pipelineAssembler.fillAll(vos);
    }
}
