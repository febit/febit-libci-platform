/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.repository;

import org.springframework.stereotype.Repository;

import org.febit.libci.core.variable.VarMeta;
import org.febit.libci.platform.common.crypto.CryptoException;
import org.febit.libci.platform.common.crypto.StoredValueCipher;
import org.febit.libci.platform.common.domain.ci.CiVariableKind;
import org.febit.libci.platform.common.domain.ci.CiVariableScope;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.jmodel.po.CiVariablePO;
import org.febit.libci.platform.workflow.repository.dao.CiVariableDao;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;

@Slf4j
@Repository
@lombok.RequiredArgsConstructor
public class CiVariableRepo {

    private static final List<CiVariableScope> ORDERED_SCOPES = List.of(
            CiVariableScope.SYSTEM,
            CiVariableScope.PROJECT,
            CiVariableScope.GIT_REPO
    );

    private final CiVariableDao dao;
    private final StoredValueCipher cipher;

    public List<Resolved> resolveForNamespace(String namespace, Long projectId, Long repoId, boolean allowProtected) {
        var rows = dao.listForJob(namespace, projectId, repoId);
        var vars = LinkedHashMap.<String, Resolved>newLinkedHashMap(rows.size());
        for (var scope : ORDERED_SCOPES) {
            for (var row : rows) {
                if (row.getScope() != scope) {
                    continue;
                }
                if (!allowProtected && Boolean.TRUE.equals(row.getProtected())) {
                    continue;
                }
                var rawValue = decrypt(row);
                if (rawValue != null) {
                    vars.put(row.getKey(), new Resolved(
                            row.getKey(),
                            rawValue,
                            metaOf(row)
                    ));
                }
            }
        }
        return List.copyOf(vars.values());
    }

    private static VarMeta metaOf(CiVariablePO row) {
        var meta = row.getKind() == CiVariableKind.FILE ? VarMeta.FILE : VarMeta.NONE;
        // Hidden means the rawValue is sealed from every reader; it must not reappear in the job log either.
        var masked = Boolean.TRUE.equals(row.getMasked()) || Boolean.TRUE.equals(row.getHidden());
        return masked ? meta.withMasked(true) : meta;
    }

    public record Resolved(
            String key,
            SecretString rawValue,
            VarMeta meta
    ) {
    }

    @Nullable
    private SecretString decrypt(CiVariablePO row) {
        var payload = row.getEncryptedValue();
        if (payload == null) {
            return SecretString.ofNullable(row.getRawValue());
        }
        try {
            return SecretString.of(cipher.decryptUtf8(payload, payload.blob()));
        } catch (CryptoException e) {
            log.error("[CiVariable] Failed to decrypt rawValue: id={} key={}", row.getId(), row.getKey(), e);
            throw new IllegalStateException("Failed to decrypt ci-variable rawValue, id=" + row.getId(), e);
        }
    }
}
