/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.util;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MdcScopeTest {

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Test
    void wrapReturnsTaskUnchangedWithoutContext() {
        var task = (Runnable) () -> {
        };
        assertThat(MdcScope.wrap(task)).isSameAs(task);
    }

    @Test
    void wrappedTaskCarriesContextToAnotherThread() throws InterruptedException {
        MDC.put("requestId", "req-1");
        var seen = new AtomicReference<String>();
        var wrapped = MdcScope.wrap(() -> seen.set(MDC.get("requestId")));

        Thread.ofVirtual().start(wrapped).join();

        assertThat(seen).hasValue("req-1");
    }

    @Test
    void wrappedTaskRestoresPreviousContextAfterRun() {
        MDC.put("requestId", "captured");
        var seenInside = new AtomicReference<String>();
        var wrapped = MdcScope.wrap(() -> seenInside.set(MDC.get("requestId")));

        MDC.put("requestId", "current");
        wrapped.run();

        assertThat(seenInside).hasValue("captured");
        assertThat(MDC.get("requestId")).isEqualTo("current");
    }

    @Test
    void wrappedTaskRestoresContextAfterFailure() {
        MDC.put("requestId", "outer");
        var wrapped = MdcScope.wrap(() -> {
            MDC.put("requestId", "inner");
            throw new IllegalStateException("boom");
        });

        assertThatThrownBy(wrapped::run).isInstanceOf(IllegalStateException.class);
        assertThat(MDC.get("requestId")).isEqualTo("outer");
    }

    @Test
    void wrappedConsumerCarriesContextAndValue() throws InterruptedException {
        MDC.put("requestId", "req-2");
        var seen = new AtomicReference<String>();
        var wrapped = MdcScope.wrap((String value) -> seen.set(value + "@" + MDC.get("requestId")));

        Thread.ofVirtual().start(() -> wrapped.accept("job")).join();

        assertThat(seen).hasValue("job@req-2");
    }
}
