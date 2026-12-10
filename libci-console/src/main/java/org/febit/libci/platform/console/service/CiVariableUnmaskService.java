/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.service;

import org.febit.lang.protocol.Page;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.crypto.StoredValueCipher;
import org.febit.libci.platform.console.model.ci.CiVariableVO;
import org.febit.libci.platform.console.util.CiVariableValuePolicy;

import java.util.List;

@Service
@lombok.RequiredArgsConstructor
public class CiVariableUnmaskService {

    private final StoredValueCipher cipher;

    public void revealMasked(CiVariableVO vo) {
        CiVariableValuePolicy.revealMasked(cipher, vo);
    }

    public void revealMasked(CiVariableVO vo, boolean unmasked) {
        CiVariableValuePolicy.rejectRevealOfHidden(vo, unmasked);
        CiVariableValuePolicy.revealMasked(cipher, vo);
    }

    public List<CiVariableVO> revealMaskedAll(List<CiVariableVO> vos) {
        vos.forEach(vo -> CiVariableValuePolicy.revealMasked(cipher, vo));
        return vos;
    }

    public Page<CiVariableVO> revealMaskedAll(Page<CiVariableVO> page) {
        return page.map(vo -> {
            CiVariableValuePolicy.revealMasked(cipher, vo);
            return vo;
        });
    }
}
