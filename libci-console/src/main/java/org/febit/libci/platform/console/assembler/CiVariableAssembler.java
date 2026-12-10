/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.febit.lang.protocol.Page;
import org.febit.lang.util.Lists;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.console.model.ci.CiVariableVO;
import org.febit.libci.platform.jmodel.po.CiVariablePO;

import java.util.List;

@Service
@lombok.RequiredArgsConstructor
public class CiVariableAssembler {

    public CiVariableVO vo(CiVariablePO po) {
        return CiVariableVO.ofMarked(po);
    }

    public List<CiVariableVO> vo(List<CiVariablePO> pos) {
        return Lists.collect(pos, CiVariableVO::ofMarked);
    }

    public Page<CiVariableVO> vo(Page<CiVariablePO> page) {
        return page.map(CiVariableVO::ofMarked);
    }

}
