/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.util;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LocalScopeTest {

    private final LocalScope<String> scope = new LocalScope<>();

    @Test
    void getEmptyWhenUnbound() {
        assertThat(scope.get()).isEmpty();
    }

    @Test
    void requireThrowsWhenUnbound() {
        assertThatThrownBy(scope::require)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("No value bound");
    }

    @Test
    void runExposesValueAndRestoresPrevious() {
        scope.run("outer", () -> {
            scope.run("inner", () -> assertThat(scope.get()).contains("inner"));
            assertThat(scope.get()).contains("outer");
        });
        assertThat(scope.get()).isEmpty();
    }

    @Test
    void runRestoresEvenWhenBodyThrows() {
        scope.run("outer", () -> {
            assertThatThrownBy(() -> scope.run("inner", () -> {
                throw new IllegalStateException("boom");
            })).isInstanceOf(IllegalStateException.class);
            assertThat(scope.get()).contains("outer");
        });
        assertThat(scope.get()).isEmpty();
    }

    @Test
    void callReturnsResultAndRestores() {
        var result = scope.call("v", () -> {
            assertThat(scope.get()).contains("v");
            return 42;
        });
        assertThat(result).isEqualTo(42);
        assertThat(scope.get()).isEmpty();
    }

    @Test
    void wrapBindsValueOnExecution() throws InterruptedException {
        var seen = new AtomicReference<String>();
        var wrapped = scope.wrap("async", () -> seen.set(scope.require()));

        Thread.ofVirtual().start(wrapped).join();

        assertThat(seen).hasValue("async");
        assertThat(scope.get()).isEmpty();
    }

    @Test
    void rejectsNullValue() {
        assertThrows(NullPointerException.class, () -> scope.run(null, () -> {
        }));
        assertThrows(NullPointerException.class, () -> scope.call(null, () -> 1));
        assertThrows(NullPointerException.class, () -> scope.wrap(null, () -> {
        }));
    }
}
