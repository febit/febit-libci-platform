/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.job;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

import org.febit.libci.engine.var.VarMeta;
import org.febit.libci.engine.var.VarsHeap;
import org.febit.libci.platform.common.domain.crypto.CipherBlob;
import org.febit.libci.platform.common.domain.crypto.CryptoKeyRef;
import org.febit.libci.platform.common.domain.crypto.WithCryptoKeyRef;

import org.jspecify.annotations.Nullable;

import java.util.Objects;

public sealed interface JobVar
        permits JobVar.Plain, JobVar.Encrypted {

    static Plain of(VarsHeap.Entry entry) {
        return new Plain(entry.name(), entry.expanded(), entry.meta());
    }

    static Plain of(String key, String value) {
        return new Plain(key, value, VarMeta.NONE);
    }

    static Plain plain(String key, String value, @Nullable VarMeta meta) {
        return new Plain(key, value, meta);
    }

    static Encrypted encrypted(String key, CryptoKeyRef keyRef, CipherBlob blob, @Nullable VarMeta meta) {
        return new Encrypted(key, keyRef, blob, meta);
    }

    @JsonCreator
    static JobVar fromJson(
            @JsonProperty("key") String key,
            @JsonProperty("value") @Nullable String value,
            @JsonProperty("encrypted") @Nullable CipherBlob encrypted,
            @JsonProperty("keyRef") @Nullable CryptoKeyRef keyRef,
            @JsonProperty("meta") @Nullable VarMeta meta
    ) {
        if ((value == null) == (encrypted == null)) {
            throw new IllegalArgumentException(
                    "Exactly one of value/encrypted must be present: key=" + key
            );
        }
        return value == null
                ? new Encrypted(key, Objects.requireNonNull(keyRef, "keyRef"), encrypted, meta)
                : new Plain(key, value, meta);
    }

    String key();

    VarMeta meta();

    default boolean sensitive() {
        return meta().masked() || meta().file();
    }

    record Plain(String key, String value, VarMeta meta) implements JobVar {

        public Plain {
            Objects.requireNonNull(key, "key");
            Objects.requireNonNull(value, "value");
            meta = meta == null ? VarMeta.NONE : meta;
        }

        public Encrypted withEncrypted(CryptoKeyRef keyRef, CipherBlob blob) {
            return new Encrypted(key, keyRef, blob, meta);
        }
    }

    record Encrypted(
            String key,
            CryptoKeyRef keyRef,
            CipherBlob encrypted,
            VarMeta meta
    ) implements JobVar, WithCryptoKeyRef {

        public Encrypted {
            Objects.requireNonNull(key, "key");
            Objects.requireNonNull(keyRef, "keyRef");
            Objects.requireNonNull(encrypted, "encrypted");
            meta = meta == null ? VarMeta.NONE : meta;
        }
    }
}
