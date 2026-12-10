/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.auth;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class DelegatedAppAuthTest {

    @Test
    void everyAccessorDelegatesToSource() {
        var source = AppAuthImpl.ofRunner(3L, b -> b
                .displayName("runner-3")
                .attrs(AuthAttrs.builder().build()));

        var delegated = DelegatedAppAuth.delegate(() -> source);

        assertSame(source, delegated.delegated());
        assertEquals(source.sid(), delegated.sid());
        assertEquals(source.kind(), delegated.kind());
        assertEquals(source.identifier(), delegated.identifier());
        assertEquals(source.displayName(), delegated.displayName());
        assertEquals(source.attrs(), delegated.attrs());
    }

    @Test
    void resolvesSourceOnEveryAccess() {
        var calls = new AtomicInteger();
        var delegated = DelegatedAppAuth.delegate(() -> {
            calls.incrementAndGet();
            return AppAuthImpl.ofBot(4L);
        });

        delegated.sid();
        delegated.kind();

        assertThat(calls).hasValue(2);
    }
}
