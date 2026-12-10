/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.jooq;

import org.jooq.JSONB;
import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.common.PasswordCredential;
import org.febit.libci.platform.common.domain.common.SshKeyAlgorithm;
import org.febit.libci.platform.common.domain.common.SshKeyCredential;
import org.febit.libci.platform.common.domain.crypto.CipherBlob;
import org.febit.libci.platform.common.domain.crypto.CryptoKeyRef;
import org.febit.libci.platform.common.domain.git.GitInstanceOauthCredential;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class LibciSpecConverterTest {

    @Test
    void beanMapRoundtrip() {
        var converter = LibciSpecConverter.forBeanMap(String.class, Integer.class);
        Map<String, Integer> map = Map.of("a", 1, "b", 2);
        var jsonb = converter.to(map);
        assertNotNull(jsonb);
        assertEquals(map, converter.from(jsonb));
    }

    @Test
    void beanListRoundtrip() {
        var converter = LibciSpecConverter.forBeanList(Integer.class);
        List<Integer> list = List.of(1, 2, 3);
        assertEquals(list, converter.from(converter.to(list)));
    }

    @Test
    void beanRoundtrip() {
        var converter = LibciSpecConverter.forBean(Sample.class);
        var sample = new Sample("x", 42);
        assertEquals(sample, converter.from(converter.to(sample)));
    }

    @Test
    void beanArrayRoundtrip() {
        var converter = LibciSpecConverter.forBeanArray(Sample.class);
        Sample[] array = {new Sample("x", 1), new Sample("y", 2)};
        Sample[] parsed = converter.from(converter.to(array));
        assertArrayEquals(array, parsed);
    }

    @Test
    void beanMapWithNonStringKey() {
        var converter = LibciSpecConverter.forBeanMap(Integer.class, String.class);
        Map<Integer, String> map = Map.of(1, "a", 2, "b");
        assertEquals(map, converter.from(converter.to(map)));
    }

    @Test
    void emptyCollectionRoundtrip() {
        var listConverter = LibciSpecConverter.forBeanList(Integer.class);
        assertEquals(List.of(), listConverter.from(listConverter.to(List.of())));

        var mapConverter = LibciSpecConverter.forBeanMap(String.class, Integer.class);
        assertEquals(Map.of(), mapConverter.from(mapConverter.to(Map.of())));
    }

    @Test
    void nullsYieldNull() {
        var converter = LibciSpecConverter.forBeanMap(String.class, Integer.class);
        assertNull(converter.to(null));
        assertNull(converter.from(null));
    }

    @Test
    void sshKeyCredentialRoundtripPreservesKeyRef() {
        var converter = LibciSpecConverter.forBean(SshKeyCredential.class);
        var credential = new SshKeyCredential(
                new CryptoKeyRef("git-repo", "v2"),
                new CipherBlob("iv", "ct"),
                new CipherBlob("iv2", "ct2"),
                SshKeyAlgorithm.RSA
        );

        assertEquals(credential, converter.from(converter.to(credential)));
    }

    @Test
    void passwordCredentialRoundtripPreservesKeyRefAndTimestamps() {
        var converter = LibciSpecConverter.forBean(PasswordCredential.class);
        var credential = new PasswordCredential(
                new CryptoKeyRef("git-repo", "v2"),
                "bot",
                new CipherBlob("iv", "ct"),
                Instant.parse("2026-01-01T00:00:00Z"),
                Instant.parse("2027-01-01T00:00:00Z")
        );

        assertEquals(credential, converter.from(converter.to(credential)));
    }

    @Test
    void oauthCredentialIgnoresLegacyRedirectUriProperty() {
        var converter = LibciSpecConverter.forBean(GitInstanceOauthCredential.class);
        var expected = new GitInstanceOauthCredential(
                new CryptoKeyRef("git-instance", "v1"), "client-1", new CipherBlob("iv", "ct"));
        var legacy = converter.to(expected).data()
                .replace("}", ",\"redirectUri\":\"https://old.example/callback\"}");

        assertEquals(expected, converter.from(JSONB.valueOf(legacy)));
    }

    record Sample(String name, int value) {
    }
}
