/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.febit.lang.protocol.Page;
import org.febit.lang.util.Lists;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.console.model.ci.CiSettingsVO;
import org.febit.libci.platform.jmodel.po.CiSettingsPO;

import java.util.List;

@Service
@lombok.RequiredArgsConstructor
public class CiSettingsAssembler {

    public CiSettingsVO vo(CiSettingsPO po) {
        return CiSettingsVO.of(po);
    }

    public List<CiSettingsVO> vo(List<CiSettingsPO> pos) {
        return Lists.collect(pos, CiSettingsVO::of);
    }

    public Page<CiSettingsVO> vo(Page<CiSettingsPO> page) {
        return page.map(CiSettingsVO::of);
    }
}
