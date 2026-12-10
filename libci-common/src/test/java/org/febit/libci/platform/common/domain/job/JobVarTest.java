/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.job;

import org.febit.lang.jackson.JacksonUtils;
import org.junit.jupiter.api.Test;

import org.febit.libci.core.VarsHeap;
import org.febit.libci.core.variable.VarDefinedPhase;
import org.febit.libci.core.variable.VarMeta;
import org.febit.libci.platform.common.domain.crypto.CipherBlob;
import org.febit.libci.platform.common.domain.crypto.CryptoKeyRef;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JobVarTest {

    private static final CipherBlob BLOB = new CipherBlob("iv", "ct");
    private static final CryptoKeyRef KEY_REF = new CryptoKeyRef("job-plan", "v1");

    @Test
    void rejectsJsonCarryingValueAndCipherAtOnce() {
        assertThatThrownBy(() -> JobVar.fromJson("TOKEN", "t", BLOB, KEY_REF, VarMeta.NONE))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Exactly one of value/encrypted");
    }

    @Test
    void rejectsJsonCarryingNeitherValueNorCipher() {
        assertThatThrownBy(() -> JobVar.fromJson("TOKEN", null, null, KEY_REF, VarMeta.NONE))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Exactly one of value/encrypted");
    }

    @Test
    void defaultsMetaToNone() {
        assertEquals(VarMeta.NONE, JobVar.plain("OPEN", "o", null).meta());
    }

    @Test
    void masksCopyOntoCipherAndDropsPlainValue() {
        var entry = new VarsHeap.Entry(VarDefinedPhase.PERSISTED_PIPELINE, "TOKEN", null, "t", VarMeta.MASKED);

        var encrypted = JobVar.of(entry).withEncrypted(KEY_REF, BLOB);

        assertTrue(encrypted instanceof JobVar.Encrypted);
        assertEquals(BLOB, encrypted.encrypted());
        assertEquals(VarMeta.MASKED, encrypted.meta());
    }

    @Test
    void encryptsPlainVarAndDropsValue() {
        var encrypted = JobVar.of("TOKEN", "t").withEncrypted(KEY_REF, BLOB);

        assertTrue(encrypted instanceof JobVar.Encrypted);
        assertEquals(BLOB, encrypted.encrypted());
        assertEquals(VarMeta.NONE, encrypted.meta());
    }

    @Test
    void readsFixtureEntriesWithoutMeta() {
        var vars = JacksonUtils.parseToList("""
                [{"key":"CI","value":"true"}]
                """, JobVar.class);

        assertEquals(List.of(JobVar.plain("CI", "true", VarMeta.NONE)), vars);
    }

    @Test
    void treatsMaskedAndFileAsSensitive() {
        assertTrue(JobVar.encrypted("TOKEN", KEY_REF, BLOB, VarMeta.MASKED).sensitive());
        assertTrue(JobVar.encrypted("TOKEN", KEY_REF, BLOB, VarMeta.FILE).sensitive());
        assertFalse(JobVar.of("OPEN", "o").sensitive());
    }

    @Test
    void factoryProducesDistinctVariants() {
        var plain = JobVar.of("OPEN", "o");
        var encrypted = JobVar.encrypted("TOKEN", KEY_REF, BLOB, VarMeta.MASKED);

        assertTrue(plain instanceof JobVar.Plain);
        assertTrue(encrypted instanceof JobVar.Encrypted);
        assertEquals("o", plain.value());
        assertEquals(BLOB, encrypted.encrypted());
    }

    @Test
    void readsLegacyEncryptedJson() {
        var metaJson = JacksonUtils.toJsonString(VarMeta.MASKED);
        var keyRefJson = JacksonUtils.toJsonString(KEY_REF);
        var vars = JacksonUtils.parseToList("""
                [{"key":"TOKEN","value":null,"encrypted":{"iv":"iv","ct":"ct"},"keyRef":%s,"meta":%s}]
                """.formatted(keyRefJson, metaJson), JobVar.class);

        assertEquals(1, vars.size());
        var first = vars.get(0);
        assertTrue(first instanceof JobVar.Encrypted);
        assertEquals(BLOB, ((JobVar.Encrypted) first).encrypted());
        assertEquals(KEY_REF, ((JobVar.Encrypted) first).keyRef());
        assertEquals(VarMeta.MASKED, first.meta());
    }

    @Test
    void readsLegacyPlainJsonWithExplicitNullCipher() {
        var vars = JacksonUtils.parseToList("""
                [{"key":"CI","value":"true","encrypted":null}]
                """, JobVar.class);

        assertEquals(1, vars.size());
        var first = vars.get(0);
        assertTrue(first instanceof JobVar.Plain);
        assertEquals("true", ((JobVar.Plain) first).value());
        assertEquals(VarMeta.NONE, first.meta());
    }

    @Test
    void roundTripsBothVariants() {
        var vars = List.of(JobVar.of("OPEN", "o"), JobVar.encrypted("TOKEN", KEY_REF, BLOB, VarMeta.FILE));

        var parsed = JacksonUtils.parseToList(JacksonUtils.toJsonString(vars), JobVar.class);

        assertEquals(vars, parsed);
    }
}
