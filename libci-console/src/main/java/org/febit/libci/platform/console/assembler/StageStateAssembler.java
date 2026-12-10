/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.febit.lang.util.Lists;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.jmodel.po.StagePO;
import org.febit.libci.platform.workflow.contract.model.StageStateVO;

import java.util.List;

@Service
public class StageStateAssembler {

    public StageStateVO vo(StagePO po) {
        return StageStateVO.of(po);
    }

    public List<StageStateVO> vo(List<StagePO> pos) {
        return Lists.collect(pos, StageStateVO::of);
    }
}
