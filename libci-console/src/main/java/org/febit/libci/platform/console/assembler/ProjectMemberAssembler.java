/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.febit.lang.protocol.Page;
import org.febit.lang.util.Lists;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.console.model.project.ProjectMemberVO;
import org.febit.libci.platform.jmodel.po.ProjectMemberPO;

import java.util.List;

@Service
@lombok.RequiredArgsConstructor
public class ProjectMemberAssembler {

    public ProjectMemberVO vo(ProjectMemberPO po) {
        return ProjectMemberVO.of(po);
    }

    public List<ProjectMemberVO> vo(List<ProjectMemberPO> pos) {
        return Lists.collect(pos, ProjectMemberVO::of);
    }

    public Page<ProjectMemberVO> vo(Page<ProjectMemberPO> page) {
        return page.map(ProjectMemberVO::of);
    }
}
