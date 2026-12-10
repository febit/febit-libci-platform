/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.febit.boot.permission.PermissionItem;
import org.febit.boot.permission.PermissionManager;
import org.febit.boot.util.Errors;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.febit.lang.util.Lists;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import org.febit.libci.platform.common.audit.Audits;
import org.febit.libci.platform.common.auth.AccountAuthCache;
import org.febit.libci.platform.common.auth.PermissionCodes;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.operation.ObjectRef;
import org.febit.libci.platform.common.util.Transactionals;
import org.febit.libci.platform.console.model.account.AccountPermissionFilter;
import org.febit.libci.platform.console.model.audit.data.PermissionGrantedData;
import org.febit.libci.platform.console.model.audit.data.PermissionRevokedData;
import org.febit.libci.platform.console.model.audit.data.PermissionSetData;
import org.febit.libci.platform.console.repository.dao.AccountDao;
import org.febit.libci.platform.console.repository.dao.AccountLivenessDao;
import org.febit.libci.platform.console.repository.dao.AccountPermissionDao;
import org.febit.libci.platform.console.util.ConsoleErrors;
import org.febit.libci.platform.jmodel.po.AccountPO;
import org.febit.libci.platform.jmodel.po.AccountPermissionPO;

import lombok.RequiredArgsConstructor;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Repository
@RequiredArgsConstructor
public class AccountPermissionRepo {

    private final AppAuth auth;

    private final AccountPermissionDao dao;
    private final PermissionManager permissionManager;
    private final AccountAuthCache authCache;

    private final AccountLivenessDao livenessDao;
    private final AccountDao accountDao;

    private final Audits audits;

    public List<String> listMyPermissions() {
        var implicit = PermissionCodes.implicitOf(auth.kind());
        return implicit == null
                ? dao.listCodesByAccount(auth.sid())
                : List.of(implicit);
    }

    public Page<AccountPermissionPO> search(Pagination page, AccountPermissionFilter form) {
        return dao.page(page, form);
    }

    public List<AccountPermissionPO> list(AccountPermissionFilter form) {
        return dao.listBy(form);
    }

    @Transactional(rollbackFor = Exception.class)
    public void add(Long accountId, Set<String> permissions) {
        var account = requireAccount(accountId);
        assertAccountGrantable(permissions);
        assertKnownPermissions(permissions);
        dao.relate(account.getId(), permissions, auth);
        evictAuthAfterCommit(account.getId());
        audits.publish(PermissionGrantedData.builder()
                .permissions(List.copyOf(permissions))
                .toEvent(ObjectRef.of(account))
        );
        livenessDao.touch(auth.sid(), Instant.now());
    }

    @Transactional(rollbackFor = Exception.class)
    public void set(Long accountId, Set<String> permissions) {
        var account = requireAccount(accountId);
        assertAccountGrantable(permissions);
        assertKnownPermissions(permissions);
        if (!permissions.contains(PermissionCodes.ADMIN)
                && dao.hasAnyPermission(account.getId(), List.of(PermissionCodes.ADMIN))) {
            assertAdminRemains(account.getId());
        }
        dao.fullRelate(account.getId(), permissions, auth);
        evictAuthAfterCommit(account.getId());
        audits.publish(PermissionSetData.builder()
                .permissions(List.copyOf(permissions))
                .toEvent(ObjectRef.of(account))
        );
        livenessDao.touch(auth.sid(), Instant.now());
    }

    @Transactional(rollbackFor = Exception.class)
    public void remove(Long accountId, Set<String> permissions) {
        var account = requireAccount(accountId);
        if (permissions.contains(PermissionCodes.ADMIN)) {
            assertAdminRemains(account.getId());
        }
        dao.unrelate(account.getId(), permissions);
        evictAuthAfterCommit(account.getId());
        audits.publish(PermissionRevokedData.builder()
                .permissions(List.copyOf(permissions))
                .toEvent(ObjectRef.of(account))
        );
        livenessDao.touch(auth.sid(), Instant.now());
    }

    private AccountPO requireAccount(Long accountId) {
        var account = accountDao.findValidById(accountId);
        Errors.NOT_FOUND.whenNull(account, "Account not found: {0}", accountId);
        assert account != null;
        return account;
    }

    private void assertKnownPermissions(Set<String> permissions) {
        var known = new HashSet<>(Lists.collect(permissionManager.getAllPermissionItems(), PermissionItem::code));
        var unknown = permissions.stream()
                .filter(code -> !known.contains(code))
                .toList();
        ConsoleErrors.CONSOLE_ACCESS_DENIED.whenFalse(
                unknown.isEmpty(),
                "Unknown permissions: {0}", unknown
        );
    }

    private void evictAuthAfterCommit(Long accountId) {
        Transactionals.afterCommit(() -> authCache.evict(accountId));
    }

    private void assertAdminRemains(Long accountId) {
        ConsoleErrors.CONSOLE_ACCESS_DENIED.whenFalse(
                dao.hasAdminOtherThan(accountId),
                "Cannot revoke the last platform admin: account {0}", accountId
        );
    }

    private static void assertAccountGrantable(Set<String> permissions) {
        var machineOnly = permissions.stream()
                .filter(PermissionCodes.WORKLOAD_CODES::contains)
                .toList();
        ConsoleErrors.CONSOLE_ACCESS_DENIED.whenFalse(
                machineOnly.isEmpty(),
                "Workload-only permissions cannot be granted to accounts: {0}", machineOnly
        );
    }

}
