/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.febit.lang.protocol.Page;
import org.febit.lang.util.Lists;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.console.model.account.AccountPublicVO;
import org.febit.libci.platform.console.model.account.AccountVO;
import org.febit.libci.platform.console.model.aware.AccountAware;
import org.febit.libci.platform.console.repository.dao.AccountDao;
import org.febit.libci.platform.console.repository.dao.AccountLivenessDao;
import org.febit.libci.platform.jmodel.po.AccountPO;

import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.List;

@Service
public class AccountAssembler {

    private final LiteAssembler<AccountAware, Long, AccountPO, AccountVO> delegate;
    private final AccountLivenessDao livenessDao;

    public AccountAssembler(AccountDao accountDao, AccountLivenessDao livenessDao) {
        this.livenessDao = livenessDao;
        this.delegate = LiteAssembler.<AccountAware, Long, AccountPO, AccountVO>builder()
                .idExtractor(AccountAware::getAccountId)
                .liteSetter(AccountAware::setAccount)
                .lister(accountDao::findByIds)
                .toLite(AccountVO::of)
                .keyOf(AccountPO::getId)
                .build();
    }

    public void fill(@Nullable AccountAware aware) {
        delegate.fill(aware);
    }

    public void fillAll(@Nullable Collection<? extends AccountAware> collection) {
        delegate.fillAll(collection);
    }

    public AccountVO vo(AccountPO po) {
        var vo = AccountVO.of(po);
        fillLastActiveAt(List.of(vo));
        fillLastLogin(vo);
        return vo;
    }

    public List<AccountVO> vo(List<AccountPO> pos) {
        var vos = Lists.collect(pos, AccountVO::of);
        fillLastActiveAt(vos);
        vos.forEach(this::fillLastLogin);
        return vos;
    }

    public Page<AccountVO> vo(Page<AccountPO> page) {
        var result = page.map(AccountVO::of);
        fillLastActiveAt(result.getRows());
        result.getRows().forEach(this::fillLastLogin);
        return result;
    }

    public AccountPublicVO publicVO(AccountPO po) {
        return AccountPublicVO.of(po);
    }

    public List<AccountPublicVO> publicVO(List<AccountPO> pos) {
        return Lists.collect(pos, AccountPublicVO::of);
    }

    public Page<AccountPublicVO> publicVO(Page<AccountPO> page) {
        return page.map(AccountPublicVO::of);
    }

    private void fillLastActiveAt(List<AccountVO> rows) {
        if (rows.isEmpty()) {
            return;
        }
        var lastActiveAt = livenessDao.findLastActiveAt(
                rows.stream().map(AccountVO::getId).toList()
        );
        rows.forEach(vo -> vo.fillLastActiveAt(lastActiveAt.get(vo.getId())));
    }

    private void fillLastLogin(AccountVO vo) {
        var login = livenessDao.findLastLogin(vo.getId());
        if (login != null) {
            vo.fillLastLogin(login.lastLoginAt(), login.lastLoginIp());
        }
    }
}
