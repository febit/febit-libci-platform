/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.job;

import org.febit.lang.jackson.JacksonUtils;
import org.junit.jupiter.api.Test;

import org.febit.libci.core.variable.VarMeta;
import org.febit.libci.platform.common.domain.crypto.CipherBlob;
import org.febit.libci.platform.common.domain.crypto.CryptoKeyRef;
import org.febit.libci.platform.common.domain.job.JobVar;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JobVarVOTest {

    private static final CipherBlob BLOB = new CipherBlob("iv", "ct");
    private static final CryptoKeyRef KEY_REF = new CryptoKeyRef("job-plan", "v1");

    @Test
    void keepsPlainValue() {
        var vo = JobVarVO.of(JobVar.of("BRANCH", "main"));

        assertEquals("BRANCH", vo.getKey());
        assertEquals("main", vo.getValue());
        assertFalse(vo.isMasked());
        assertFalse(vo.isFile());
    }

    @Test
    void dropsMaskedValueAndKeepsKeyAndMarker() {
        var vo = JobVarVO.of(JobVar.encrypted("TOKEN", KEY_REF, BLOB, VarMeta.MASKED));

        assertEquals("TOKEN", vo.getKey());
        assertTrue(vo.isMasked());
        assertNull(vo.getValue());
    }

    @Test
    void dropsFileValueAndKeepsKeyAndMarker() {
        var vo = JobVarVO.of(JobVar.encrypted("CERT", KEY_REF, BLOB, VarMeta.FILE));

        assertEquals("CERT", vo.getKey());
        assertTrue(vo.isFile());
        assertNull(vo.getValue());
    }

    @Test
    void neverSerializesTheCiphertext() {
        var json = JacksonUtils.toJsonString(JobVarVO.of(JobVar.encrypted("TOKEN", KEY_REF, BLOB, VarMeta.MASKED)));

        assertThat(json)
                .doesNotContain("encrypted")
                .doesNotContain("\"ct\"");
    }
}
