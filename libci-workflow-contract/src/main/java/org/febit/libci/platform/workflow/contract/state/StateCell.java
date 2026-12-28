/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.state;

public interface StateCell<K, S> {

    K key();

    S value();

    long version();

    StateCell<K, S> withValue(S value);

    StateCell<K, S> withVersion(long version);
}
