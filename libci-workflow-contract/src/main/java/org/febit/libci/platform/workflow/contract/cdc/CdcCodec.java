/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.cdc;

import org.febit.lang.jackson.JacksonUtils;
import org.febit.lang.util.PatternFormatter;

import org.febit.libci.platform.common.domain.cdc.CdcChange;
import org.febit.libci.platform.workflow.contract.cdc.event.CdcEvent;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

@Slf4j
record CdcCodec<S, V, E extends CdcEvent>(
        String rule,
        PatternFormatter<S> keySchema,
        Class<V> valueType,
        EventFactory<S, V, E> factory
) {

    @FunctionalInterface
    interface EventFactory<S, V, E extends CdcEvent> {
        @Nullable
        E create(S stub, @Nullable V prev, @Nullable V next, long revision);
    }

    @Nullable
    E decode(@Nullable CdcChange change) {
        if (change == null || !rule.equals(change.rule())) {
            return null;
        }
        var revision = change.revision();
        if (revision == null) {
            return null;
        }
        var stub = stub(change.key());
        if (stub == null) {
            return null;
        }
        var prev = state(change.key(), change.prevValue());
        if (change.isDelete()) {
            return prev == null ? null : factory.create(stub, prev, null, revision);
        }
        var next = state(change.key(), change.value());
        return next == null ? null : factory.create(stub, prev, next, revision);
    }

    @Nullable
    S stub(@Nullable String key) {
        if (key == null) {
            return null;
        }
        try {
            return keySchema.parse(key);
        } catch (RuntimeException e) {
            log.warn("[CDC] Failed to parse {} key={}", rule, key, e);
            return null;
        }
    }

    @Nullable
    V state(@Nullable String key, @Nullable String value) {
        if (value == null || value.isEmpty()) {
            return null;
        }
        try {
            return JacksonUtils.parse(value, valueType);
        } catch (Exception e) {
            log.warn("[CDC] Failed to decode {} state, key={}", rule, key, e);
            return null;
        }
    }
}
