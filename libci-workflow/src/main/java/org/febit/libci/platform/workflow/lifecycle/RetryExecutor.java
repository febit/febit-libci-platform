/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.lifecycle;

import org.febit.libci.platform.workflow.contract.model.LifecycleResult;

import java.util.function.Function;

@FunctionalInterface
public interface RetryExecutor {

    <K, V> LifecycleResult<V> withRetry(K stub, Function<K, LifecycleResult<V>> action);
}
