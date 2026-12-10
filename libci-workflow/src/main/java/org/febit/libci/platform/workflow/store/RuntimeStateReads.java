/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.store;

import io.etcd.jetcd.ByteSequence;
import io.etcd.jetcd.KV;
import io.etcd.jetcd.kv.GetResponse;
import io.etcd.jetcd.options.GetOption;
import org.febit.common.etcd.store.EtcdAccessor;
import org.febit.common.etcd.store.ExceptionUtils;
import org.febit.common.etcd.store.KVRecord;
import org.febit.common.etcd.store.codec.KVCodec;

import lombok.experimental.UtilityClass;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/**
 * Keeps "absent" apart from "undecodable": reading an undecodable record as absent would drop live runtime state.
 */
@UtilityClass
class RuntimeStateReads {

    static <K, V> @Nullable KVRecord<K, V> find(
            EtcdAccessor<K, V> accessor,
            KV kv,
            KVCodec<K, V> codec,
            K key,
            String what
    ) {
        Optional<KVRecord<K, V>> record;
        try {
            record = accessor.get(key);
        } catch (RuntimeException e) {
            if (RuntimeStateUnreadableException.isUnreadable(e)) {
                throw new RuntimeStateUnreadableException("Failed to read " + what + ": " + key, e);
            }
            throw e;
        }
        if (record.isPresent()) {
            return record.get();
        }
        if (exists(kv, codec.key().encode(key), key, what)) {
            throw new RuntimeStateUnreadableException(what + " is present but undecodable: " + key, null);
        }
        return null;
    }

    private static boolean exists(KV kv, ByteSequence encoded, Object key, String what) {
        GetResponse resp;
        try {
            resp = kv.get(encoded, GetOption.builder().withLimit(1L).withKeysOnly(true).build()).get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeStateUnreadableException(
                    "Interrupted while confirming " + what + ": " + key, e);
        } catch (Exception e) {
            throw new RuntimeStateUnreadableException(
                    "Failed to confirm " + what + ": " + key,
                    ExceptionUtils.unwrap(e, "Failed to get key: " + key));
        }
        return resp.getCount() > 0;
    }
}
