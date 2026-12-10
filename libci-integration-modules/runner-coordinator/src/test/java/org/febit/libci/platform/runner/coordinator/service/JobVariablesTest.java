/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.service;

import org.junit.jupiter.api.Test;

import org.febit.libci.core.VarsHeap;
import org.febit.libci.core.variable.VarDefinedPhase;
import org.febit.libci.core.variable.VarMeta;
import org.febit.libci.platform.common.crypto.CryptoException;
import org.febit.libci.platform.common.crypto.StoredValueCipher;
import org.febit.libci.platform.common.domain.crypto.CipherBlob;
import org.febit.libci.platform.common.domain.crypto.CryptoKeyRef;
import org.febit.libci.platform.common.domain.job.JobVar;
import org.febit.libci.platform.jmodel.po.JobPlanPO;
import org.febit.libci.platform.runner.coordinator.model.job.JobRequestVO;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class JobVariablesTest {

    private static final CryptoKeyRef KEY_REF = new CryptoKeyRef("job-plan", "v1");
    private static final CipherBlob BLOB = new CipherBlob("iv", "ct");

    private final StoredValueCipher cipher = mock(StoredValueCipher.class);

    private static VarsHeap.Entry entry(VarMeta meta) {
        return new VarsHeap.Entry(VarDefinedPhase.PERSISTED_PIPELINE, "TOKEN", null, "t", meta);
    }

    private static JobPlanPO jobPlan() {
        var po = new JobPlanPO();
        po.setId(77L);
        return po;
    }

    @Test
    void carriesMaskedMarkOntoThePayloadVariable() {
        var masked = JobRequestVO.Variable.of(entry(VarMeta.MASKED));

        assertEquals("TOKEN", masked.key());
        assertEquals("t", masked.value());
        assertTrue(masked.masked());
        assertFalse(masked.file());
    }

    @Test
    void carriesFileMarkOntoThePayloadVariable() {
        var file = JobRequestVO.Variable.of(entry(VarMeta.FILE));

        assertTrue(file.file());
        assertFalse(file.masked());
    }

    @Test
    void absentMarkDefaultsToFalse() {
        var plain = JobRequestVO.Variable.of(entry(VarMeta.NONE));

        assertFalse(plain.masked());
        assertFalse(plain.file());
        assertTrue(plain.raw());
        assertFalse(plain.isPublic());
    }

    @Test
    void keepsPlainValueAsIs() {
        var value = JobRequestComposer.resolveValue(cipher, jobPlan(), JobVar.of("OPEN", "o"));

        assertEquals("o", value);
    }

    @Test
    void decryptsValueWithRowKey() throws CryptoException {
        when(cipher.decryptUtf8(any(), any())).thenReturn("t");
        var jobVar = JobVar.encrypted("TOKEN", KEY_REF, BLOB, VarMeta.MASKED);

        assertEquals("t", JobRequestComposer.resolveValue(cipher, jobPlan(), jobVar));
    }

    @Test
    void missingRowKeyFailsLoud() {
        assertThatThrownBy(() -> JobVar.encrypted("TOKEN", null, BLOB, VarMeta.MASKED))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("keyRef");
    }

    @Test
    void decryptFailureFailsLoud() throws CryptoException {
        when(cipher.decryptUtf8(any(), any())).thenThrow(new CryptoException("boom"));
        var jobVar = JobVar.encrypted("TOKEN", KEY_REF, BLOB, VarMeta.MASKED);
        var plan = jobPlan();

        assertThatThrownBy(() -> JobRequestComposer.resolveValue(cipher, plan, jobVar))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Failed to decrypt job variable");
    }
}
