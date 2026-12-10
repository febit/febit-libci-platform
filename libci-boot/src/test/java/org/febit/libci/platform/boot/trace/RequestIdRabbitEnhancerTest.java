/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.trace;

import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;

import org.febit.libci.platform.boot.trace.RequestIdRabbitEnhancer.RabbitRequestIdAdvice;
import org.febit.libci.platform.common.web.RequestIdKeys;

import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RequestIdRabbitEnhancerTest {

    private final RequestIdRabbitEnhancer enhancer = new RequestIdRabbitEnhancer();

    private static Message messageWithId(String id) {
        var properties = new MessageProperties();
        if (id != null) {
            properties.setHeader(RequestIdKeys.HEADER_NAME, id);
        }
        return new Message(new byte[0], properties);
    }

    private static MethodInvocation invocation(Object[] args, Runnable duringProceed) {
        var invocation = mock(MethodInvocation.class);
        when(invocation.getArguments()).thenReturn(args);
        try {
            when(invocation.proceed()).thenAnswer(inv -> {
                duringProceed.run();
                return "result";
            });
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        }
        return invocation;
    }

    @AfterEach
    void tearDown() {
        MDC.clear();
    }

    @Test
    void leavesNonFactoryBeanUntouched() {
        var bean = new Object();

        assertSame(bean, enhancer.postProcessAfterInitialization(bean, "bean"));
    }

    @Test
    void appendsAdviceToFactoryChain() {
        var factory = new SimpleRabbitListenerContainerFactory();

        assertSame(factory, enhancer.postProcessAfterInitialization(factory, "factory"));
        assertThat(factory.getAdviceChain())
                .hasSize(1)
                .allMatch(advice -> advice instanceof RabbitRequestIdAdvice);
    }

    @Test
    void preservesExistingAdviceChain() {
        var factory = new SimpleRabbitListenerContainerFactory();
        MethodInterceptor existing = invocation -> invocation.proceed();
        factory.setAdviceChain(existing);

        enhancer.postProcessAfterInitialization(factory, "factory");

        var chain = factory.getAdviceChain();
        assertThat(chain).hasSize(2);
        assertSame(existing, chain[0]);
        assertInstanceOf(RabbitRequestIdAdvice.class, chain[1]);
    }

    @Test
    void advicePropagatesMessageHeaderId() throws Throwable {
        var seen = new AtomicReference<String>();
        var invocation = invocation(new Object[]{messageWithId("upstream-7")},
                () -> seen.set(MDC.get(RequestIdKeys.MDC_KEY)));

        var result = new RabbitRequestIdAdvice().invoke(invocation);

        assertEquals("result", result);
        assertEquals("upstream-7", seen.get());
        assertNull(MDC.get(RequestIdKeys.MDC_KEY));
    }

    @Test
    void adviceRestoresPreviousRequestId() throws Throwable {
        MDC.put(RequestIdKeys.MDC_KEY, "outer-9");
        var seen = new AtomicReference<String>();
        var invocation = invocation(new Object[]{messageWithId("upstream-7")},
                () -> seen.set(MDC.get(RequestIdKeys.MDC_KEY)));

        new RabbitRequestIdAdvice().invoke(invocation);

        assertEquals("upstream-7", seen.get());
        assertEquals("outer-9", MDC.get(RequestIdKeys.MDC_KEY));
    }

    @Test
    void adviceGeneratesIdWhenHeaderMissing() throws Throwable {
        var seen = new AtomicReference<String>();
        var invocation = invocation(new Object[]{messageWithId(null)},
                () -> seen.set(MDC.get(RequestIdKeys.MDC_KEY)));

        new RabbitRequestIdAdvice().invoke(invocation);

        assertThat(seen.get()).isNotBlank();
    }

    @Test
    void adviceGeneratesIdWhenFirstArgumentIsNotMessage() throws Throwable {
        var seen = new AtomicReference<String>();
        var invocation = invocation(new Object[]{"not-a-message"},
                () -> seen.set(MDC.get(RequestIdKeys.MDC_KEY)));

        new RabbitRequestIdAdvice().invoke(invocation);

        assertThat(seen.get()).isNotBlank();
    }

    @Test
    void adviceGeneratesIdWithoutArguments() throws Throwable {
        var seen = new ArrayList<String>();
        var invocation = invocation(new Object[0], () -> seen.add(MDC.get(RequestIdKeys.MDC_KEY)));

        new RabbitRequestIdAdvice().invoke(invocation);

        assertThat(seen).hasSize(1);
        assertThat(seen.get(0)).isNotBlank();
    }

    @Test
    void adviceClearsMdcWhenInvocationFails() throws Throwable {
        var invocation = mock(MethodInvocation.class);
        when(invocation.getArguments()).thenReturn(new Object[]{messageWithId("upstream-7")});
        when(invocation.proceed()).thenThrow(new IllegalStateException("boom"));

        assertThatThrownBy(() -> new RabbitRequestIdAdvice().invoke(invocation))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("boom");

        assertNull(MDC.get(RequestIdKeys.MDC_KEY));
    }
}
