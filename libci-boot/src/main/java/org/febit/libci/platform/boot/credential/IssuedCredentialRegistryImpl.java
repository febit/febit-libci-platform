/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.credential;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import org.febit.libci.platform.boot.credential.repository.IssuedCredentialLedgerDao;
import org.febit.libci.platform.boot.util.IssuedCredentialErrors;
import org.febit.libci.platform.boot.util.SqlStates;
import org.febit.libci.platform.common.credential.IssuedCredentialChecker;
import org.febit.libci.platform.common.credential.IssuedCredentialRegistry;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialIssuance;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialScope;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialSubjectType;
import org.febit.libci.platform.common.util.Transactionals;
import org.febit.libci.platform.jmodel.po.IssuedCredentialPO;

import lombok.extern.slf4j.Slf4j;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

@Slf4j
@Component
@lombok.RequiredArgsConstructor
public class IssuedCredentialRegistryImpl implements IssuedCredentialRegistry {

    private static final String ROTATION_GROUP_INDEX = "uk_issued_credential_rotation_group";

    private final IssuedCredentialLedgerDao dao;
    private final IssuedCredentialChecker checker;
    private final AppAuth auth;

    @Override
    public Long nextId() {
        return dao.nextId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void register(Long id, IssuedCredentialIssuance issuance) {
        if (issuance.rotationGroup() != null) {
            throw new IllegalArgumentException("register() rejects a rotation group; use supersede()");
        }
        record(id, issuance);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void supersede(Long id, IssuedCredentialIssuance issuance) {
        var group = requireRotationGroup(issuance);
        var oldIds = dao.findActiveIdsByRotationGroup(group);
        dao.revokeByRotationGroup(group, auth);
        try {
            record(id, issuance);
        } catch (RuntimeException e) {
            if (SqlStates.isUniqueViolation(e, ROTATION_GROUP_INDEX)) {
                log.info("[IssuedCredential] rotation conflict code={} group={} id={}",
                        IssuedCredentialErrors.ISSUED_CREDENTIAL_ROTATION_CONFLICT.name(), group, id);
                throw IssuedCredentialErrors.ISSUED_CREDENTIAL_ROTATION_CONFLICT.exception(
                        "Concurrent credential rotation, please retry");
            }
            throw e;
        }
        invalidateAfterCommit(oldIds);
        log.info("[IssuedCredential] superseded group={} id={}", group, id);
    }

    private static String requireRotationGroup(IssuedCredentialIssuance issuance) {
        var group = issuance.rotationGroup();
        if (group == null) {
            throw new IllegalArgumentException("supersede() requires a rotation group");
        }
        var expected = IssuedCredentialIssuance.rotationGroupOf(issuance.subjectType(), issuance.subjectId());
        if (!expected.equals(group)) {
            throw new IllegalArgumentException(
                    "rotationGroup must match subject: expected " + expected + " but was " + group);
        }
        return group;
    }

    private void record(Long id, IssuedCredentialIssuance issuance) {
        var po = new IssuedCredentialPO();
        po.setId(id);
        po.setSubjectType(issuance.subjectType());
        po.setSubjectId(issuance.subjectId());
        po.setRotationGroup(issuance.rotationGroup());
        po.setScopeType(issuance.scopeType());
        po.setScopeId(issuance.scopeId());
        po.setName(issuance.name());
        po.setExpiresAt(issuance.expiresAt());
        po.setSigningKeyId(issuance.signingKeyId());
        po.setCreatedAt(Instant.now());
        po.setCreatedBy(auth.identifier());
        dao.insert(po);
        log.info("[IssuedCredential] recorded id={} subject={}:{} group={} expiresAt={} by={}",
                id, issuance.subjectType(), issuance.subjectId(), issuance.rotationGroup(),
                issuance.expiresAt(), po.getCreatedBy());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean revoke(Long id) {
        if (dao.revoke(id, auth) == 0) {
            log.debug("[IssuedCredential] revoke skipped, already revoked or missing id={}", id);
            return false;
        }
        invalidateAfterCommit(List.of(id));
        log.info("[IssuedCredential] revoked id={} by={}", id, auth.identifier());
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int revokeBySubject(IssuedCredentialSubjectType subjectType, String subjectId) {
        var ids = dao.findActiveIdsBySubject(subjectType, subjectId);
        var affected = dao.revokeBySubject(subjectType, subjectId, auth);
        if (affected == 0) {
            log.debug("[IssuedCredential] revoke by subject skipped subject={}:{}", subjectType, subjectId);
            return 0;
        }
        invalidateAfterCommit(ids);
        log.info("[IssuedCredential] revoked by subject subject={}:{} affected={} by={}",
                subjectType, subjectId, affected, auth.identifier());
        return affected;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int revokeByScope(IssuedCredentialScope scopeType, String scopeId) {
        var ids = dao.findActiveIdsByScope(scopeType, scopeId);
        var affected = dao.revokeByScope(scopeType, scopeId, auth);
        if (affected == 0) {
            log.debug("[IssuedCredential] revoke by scope skipped scope={}:{}", scopeType, scopeId);
            return 0;
        }
        invalidateAfterCommit(ids);
        log.info("[IssuedCredential] revoked by scope scope={}:{} affected={} by={}",
                scopeType, scopeId, affected, auth.identifier());
        return affected;
    }

    private void invalidateAfterCommit(Collection<Long> ids) {
        if (!ids.isEmpty()) {
            Transactionals.afterCommit(() -> checker.invalidate(ids));
        }
    }
}
