/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.febit.lang.protocol.Page;
import org.febit.lang.util.Lists;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.console.model.account.AccountPermissionVO;
import org.febit.libci.platform.jmodel.po.AccountPermissionPO;

import java.util.List;

@Service
@lombok.RequiredArgsConstructor
public class AccountPermissionAssembler {

    private final AccountAssembler accountAssembler;

    public AccountPermissionVO vo(AccountPermissionPO po) {
        var vo = AccountPermissionVO.of(po);
        fillAll(List.of(vo));
        return vo;
    }

    public List<AccountPermissionVO> vo(List<AccountPermissionPO> pos) {
        var vos = Lists.collect(pos, AccountPermissionVO::of);
        fillAll(vos);
        return vos;
    }

    public Page<AccountPermissionVO> vo(Page<AccountPermissionPO> page) {
        var result = page.map(AccountPermissionVO::of);
        fillAll(result.getRows());
        return result;
    }

    private void fillAll(List<AccountPermissionVO> vos) {
        if (vos.isEmpty()) {
            return;
        }
        accountAssembler.fillAll(vos);
    }
}
