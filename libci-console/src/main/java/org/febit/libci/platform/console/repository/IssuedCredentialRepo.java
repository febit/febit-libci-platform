/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.domain.iam.IssuedCredentialScope;
import org.febit.libci.platform.console.model.iam.IssuedCredentialFilter;
import org.febit.libci.platform.console.repository.dao.IssuedCredentialDao;
import org.febit.libci.platform.jmodel.po.IssuedCredentialPO;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;

@Repository
@lombok.RequiredArgsConstructor
public class IssuedCredentialRepo {

    private final IssuedCredentialDao dao;

    @Nullable
    public IssuedCredentialPO findById(Long id) {
        return dao.findById(id);
    }

    public Page<IssuedCredentialPO> search(Pagination page, IssuedCredentialFilter form) {
        return dao.page(page, form);
    }

    public List<IssuedCredentialPO> listByScope(IssuedCredentialScope scopeType, String scopeId) {
        return dao.listByScope(scopeType, scopeId);
    }

    public List<IssuedCredentialPO> listActiveByScope(IssuedCredentialScope scopeType, String scopeId) {
        return dao.listByScope(scopeType, scopeId).stream()
                .filter(po -> po.getRevokedAt() == null)
                .toList();
    }

    public List<IssuedCredentialPO> listExpiringWithin(Instant now, Instant before) {
        return dao.listExpiringWithin(now, before);
    }
}
