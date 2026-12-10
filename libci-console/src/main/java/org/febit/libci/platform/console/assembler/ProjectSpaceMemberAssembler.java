/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.febit.lang.protocol.Page;
import org.febit.lang.util.Lists;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.console.model.projectspace.ProjectSpaceMemberVO;
import org.febit.libci.platform.jmodel.po.ProjectSpaceMemberPO;

import java.util.List;

@Service
@lombok.RequiredArgsConstructor
public class ProjectSpaceMemberAssembler {

    public ProjectSpaceMemberVO vo(ProjectSpaceMemberPO po) {
        return ProjectSpaceMemberVO.of(po);
    }

    public List<ProjectSpaceMemberVO> vo(List<ProjectSpaceMemberPO> pos) {
        return Lists.collect(pos, ProjectSpaceMemberVO::of);
    }

    public Page<ProjectSpaceMemberVO> vo(Page<ProjectSpaceMemberPO> page) {
        return page.map(ProjectSpaceMemberVO::of);
    }
}
