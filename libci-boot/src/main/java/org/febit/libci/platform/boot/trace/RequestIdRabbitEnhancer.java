/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.trace;

import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.apache.commons.lang3.ArrayUtils;
import org.slf4j.MDC;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.web.RequestIdKeys;

import org.jspecify.annotations.Nullable;

@Component
@ConditionalOnClass(SimpleRabbitListenerContainerFactory.class)
public class RequestIdRabbitEnhancer implements BeanPostProcessor {

    private final RabbitRequestIdAdvice advice = new RabbitRequestIdAdvice();

    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) throws BeansException {
        if (!(bean instanceof SimpleRabbitListenerContainerFactory factory)) {
            return bean;
        }
        var existing = factory.getAdviceChain();
        factory.setAdviceChain(ArrayUtils.add(existing, advice));
        return factory;
    }

    public static class RabbitRequestIdAdvice implements MethodInterceptor {

        private static @Nullable String requestIdOf(Object[] args) {
            if (args.length == 0 || !(args[0] instanceof Message message)) {
                return null;
            }
            var value = message.getMessageProperties().getHeader(RequestIdKeys.HEADER_NAME);
            return value instanceof String s ? s : null;
        }

        @Override
        public Object invoke(MethodInvocation invocation) throws Throwable {
            var previous = MDC.getCopyOfContextMap();
            var id = RequestIds.resolveOrGenerate(requestIdOf(invocation.getArguments()));
            MDC.put(RequestIdKeys.MDC_KEY, id);
            try {
                return invocation.proceed();
            } finally {
                if (previous == null) {
                    MDC.clear();
                } else {
                    MDC.setContextMap(previous);
                }
            }
        }
    }
}
