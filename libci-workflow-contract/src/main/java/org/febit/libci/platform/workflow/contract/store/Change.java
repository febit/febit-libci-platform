/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.store;

public sealed interface Change<K, V> permits Change.Cas, Change.Put, Change.IfAbsent {

    static <K, V> Change<K, V> cas(K key, V value, long expectedVersion) {
        return new Cas<>(key, value, expectedVersion);
    }

    static <K, V> Change<K, V> put(K key, V value) {
        return new Put<>(key, value);
    }

    static <K, V> Change<K, V> ifAbsent(K key, V value) {
        return new IfAbsent<>(key, value);
    }

    K key();

    V value();

    record Cas<K, V>(K key, V value, long expectedVersion) implements Change<K, V> {
    }

    record Put<K, V>(K key, V value) implements Change<K, V> {
    }

    record IfAbsent<K, V>(K key, V value) implements Change<K, V> {
    }
}
