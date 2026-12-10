/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.repository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.core.variable.VarMeta;
import org.febit.libci.platform.boot.config.CipherProps;
import org.febit.libci.platform.boot.crypto.StaticStoredValueCipher;
import org.febit.libci.platform.common.crypto.CryptoException;
import org.febit.libci.platform.common.crypto.StoredValueCipher;
import org.febit.libci.platform.common.domain.ci.CiVariableKind;
import org.febit.libci.platform.common.domain.ci.CiVariableScope;
import org.febit.libci.platform.common.domain.crypto.CipherBlob;
import org.febit.libci.platform.common.domain.crypto.CipherPayload;
import org.febit.libci.platform.common.domain.crypto.CryptoKeyRef;
import org.febit.libci.platform.jmodel.po.CiVariablePO;
import org.febit.libci.platform.workflow.repository.dao.CiVariableDao;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CiVariableRepoTest {

    private static final String NAMESPACE = "prod";
    private static final Long PROJECT_ID = 7L;
    private static final Long REPO_ID = 9101L;
    private static final CryptoKeyRef KEY_REF = new CryptoKeyRef("ci-variable", "v1");

    @Mock
    private CiVariableDao dao;
    @Mock
    private StoredValueCipher cipher;

    @InjectMocks
    private CiVariableRepo repo;

    private static CiVariablePO plain(CiVariableScope scope, String key, @Nullable String rawValue) {
        var po = new CiVariablePO();
        po.setScope(scope);
        po.setKind(CiVariableKind.ENV);
        po.setKey(key);
        po.setRawValue(rawValue);
        return po;
    }

    private static CiVariablePO file(CiVariableScope scope, String key, String rawValue) {
        var po = plain(scope, key, rawValue);
        po.setKind(CiVariableKind.FILE);
        return po;
    }

    private static CiVariablePO masked(CiVariableScope scope, String key) {
        var po = new CiVariablePO();
        po.setScope(scope);
        po.setKind(CiVariableKind.ENV);
        po.setKey(key);
        po.setEncryptedValue(new CipherPayload(KEY_REF, new CipherBlob("iv", "ct")));
        return po;
    }

    @Test
    void narrowerScopeOverridesWider() {
        given(
                plain(CiVariableScope.GIT_REPO, "TOKEN", "repo"),
                plain(CiVariableScope.SYSTEM, "TOKEN", "system"),
                plain(CiVariableScope.PROJECT, "TOKEN", "project")
        );

        var vars = values(repo.resolveForNamespace(NAMESPACE, PROJECT_ID, REPO_ID, true));

        assertEquals(Map.of("TOKEN", "repo"), vars);
        verify(dao, times(1)).listForJob(NAMESPACE, PROJECT_ID, REPO_ID);
    }

    @Test
    void projectOverridesSystemWithoutRepoVariable() {
        given(
                plain(CiVariableScope.PROJECT, "TOKEN", "project"),
                plain(CiVariableScope.SYSTEM, "TOKEN", "system")
        );

        var vars = values(repo.resolveForNamespace(NAMESPACE, PROJECT_ID, REPO_ID, true));

        assertEquals(Map.of("TOKEN", "project"), vars);
    }

    @Test
    void keepsVariablesOfDistinctKeys() {
        given(
                plain(CiVariableScope.SYSTEM, "A", "system"),
                plain(CiVariableScope.PROJECT, "B", "project"),
                plain(CiVariableScope.GIT_REPO, "C", "repo")
        );

        var vars = values(repo.resolveForNamespace(NAMESPACE, PROJECT_ID, REPO_ID, true));

        assertEquals(Map.of("A", "system", "B", "project", "C", "repo"), vars);
    }

    @Test
    void decryptsMaskedValue() throws CryptoException {
        given(masked(CiVariableScope.GIT_REPO, "SECRET"));
        doReturn("plain").when(cipher).decryptUtf8(any(), any());

        var vars = values(repo.resolveForNamespace(NAMESPACE, PROJECT_ID, REPO_ID, true));

        assertEquals(Map.of("SECRET", "plain"), vars);
    }

    @Test
    void skipsVariableWithoutValue() {
        given(plain(CiVariableScope.GIT_REPO, "EMPTY", null));

        var vars = values(repo.resolveForNamespace(NAMESPACE, PROJECT_ID, REPO_ID, true));

        assertThat(vars).isEmpty();
    }

    @Test
    void maskedValueWithoutEncryptionKeyFails() {
        var po = masked(CiVariableScope.GIT_REPO, "SECRET");
        po.setEncryptedValue(new CipherPayload(null, po.getEncryptedValue().blob()));
        given(po);
        var realRepo = new CiVariableRepo(dao, new StaticStoredValueCipher(new CipherProps(Map.of())));

        assertThatThrownBy(() -> realRepo.resolveForNamespace(NAMESPACE, PROJECT_ID, REPO_ID, true))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Failed to decrypt ci-variable rawValue")
                .hasCauseInstanceOf(CryptoException.class);
    }

    @Test
    void decryptFailureFails() throws CryptoException {
        given(masked(CiVariableScope.GIT_REPO, "SECRET"));
        doThrow(new CryptoException("boom")).when(cipher).decryptUtf8(any(), any());

        assertThatThrownBy(() -> repo.resolveForNamespace(NAMESPACE, PROJECT_ID, REPO_ID, true))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Failed to decrypt ci-variable rawValue");
    }

    @Test
    void dropsProtectedVariablesOutsideProtectedContext() {
        var plain = plain(CiVariableScope.PROJECT, "OPEN", "open");
        var guarded = plain(CiVariableScope.GIT_REPO, "SECRET", "secret");
        guarded.setProtected(true);
        given(plain, guarded);

        var vars = values(repo.resolveForNamespace(NAMESPACE, PROJECT_ID, REPO_ID, false));

        assertEquals(Map.of("OPEN", "open"), vars);
    }

    @Test
    void keepsProtectedVariablesInProtectedContext() {
        var guarded = plain(CiVariableScope.GIT_REPO, "SECRET", "secret");
        guarded.setProtected(true);
        given(guarded);

        var vars = values(repo.resolveForNamespace(NAMESPACE, PROJECT_ID, REPO_ID, true));

        assertEquals(Map.of("SECRET", "secret"), vars);
    }

    @Test
    void reportsMaskedFlag() {
        var masked = plain(CiVariableScope.PROJECT, "TOKEN", "token");
        masked.setMasked(true);
        var open = plain(CiVariableScope.GIT_REPO, "OPEN", "open");
        given(masked, open);

        var resolved = repo.resolveForNamespace(NAMESPACE, PROJECT_ID, REPO_ID, true);

        assertThat(resolved).extracting(
                CiVariableRepo.Resolved::key,
                CiVariableRepo.Resolved::meta
        ).containsExactly(
                tuple("TOKEN", VarMeta.MASKED),
                tuple("OPEN", VarMeta.NONE)
        );
    }

    @Test
    void hiddenVariablesAreMaskedEvenWithoutTheMaskedFlag() {
        var hidden = plain(CiVariableScope.PROJECT, "SEALED", "sealed");
        hidden.setHidden(true);
        given(hidden);

        var resolved = repo.resolveForNamespace(NAMESPACE, PROJECT_ID, REPO_ID, true);

        assertThat(resolved).extracting(
                CiVariableRepo.Resolved::key,
                CiVariableRepo.Resolved::meta
        ).containsExactly(tuple("SEALED", VarMeta.MASKED));
    }

    @Test
    void reportsFileKind() {
        var env = plain(CiVariableScope.PROJECT, "TOKEN", "token");
        var file = file(CiVariableScope.GIT_REPO, "CERT", "pem");
        given(env, file);

        var resolved = repo.resolveForNamespace(NAMESPACE, PROJECT_ID, REPO_ID, true);

        assertThat(resolved).extracting(
                CiVariableRepo.Resolved::key,
                CiVariableRepo.Resolved::meta
        ).containsExactly(
                tuple("TOKEN", VarMeta.NONE),
                tuple("CERT", VarMeta.FILE)
        );
    }

    @Test
    void fileKindKeepsMaskedFlag() {
        var file = file(CiVariableScope.GIT_REPO, "CERT", "pem");
        file.setMasked(true);
        given(file);

        assertThat(repo.resolveForNamespace(NAMESPACE, PROJECT_ID, REPO_ID, true))
                .extracting(CiVariableRepo.Resolved::meta)
                .containsExactly(VarMeta.FILE.withMasked(true));
    }

    private static Map<String, String> values(List<CiVariableRepo.Resolved> resolved) {
        return resolved.stream().collect(Collectors.toMap(
                CiVariableRepo.Resolved::key,
                r -> r.rawValue().reveal()
        ));
    }

    private void given(CiVariablePO... rows) {
        when(dao.listForJob(NAMESPACE, PROJECT_ID, REPO_ID)).thenReturn(List.of(rows));
    }
}
