/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.febit.lang.protocol.Page;
import org.febit.lang.util.Lists;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.console.model.ci.CiVarNamespaceVO;
import org.febit.libci.platform.jmodel.po.CiVarNamespacePO;

import java.util.List;

@Service
@lombok.RequiredArgsConstructor
public class CiVarNamespaceAssembler {

    public CiVarNamespaceVO vo(CiVarNamespacePO po) {
        return CiVarNamespaceVO.of(po);
    }

    public List<CiVarNamespaceVO> vo(List<CiVarNamespacePO> pos) {
        return Lists.collect(pos, CiVarNamespaceVO::of);
    }

    public Page<CiVarNamespaceVO> vo(Page<CiVarNamespacePO> page) {
        return page.map(CiVarNamespaceVO::of);
    }
}
