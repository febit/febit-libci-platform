/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.bus;

import org.febit.lang.pubsub.ISubscriber;

import org.febit.libci.platform.common.bus.AppEvent;

import lombok.experimental.Accessors;

import java.lang.invoke.MethodHandle;
import java.util.List;

@Accessors(fluent = true)
public record EventSubscriber(
        Object bean,
        Class<?> beanType,
        MethodHandle handle,
        Class<?> eventType,
        String methodName
) implements ISubscriber<AppEvent> {

    @Override
    public List<Class<?>> subjectTypes() {
        return List.of(eventType);
    }

    public void onEvent(AppEvent event) {
        try {
            handle.invoke(bean, event);
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable e) {
            throw new RuntimeException(e.getMessage(), e);
        }
    }

    public String key() {
        return beanType().getSimpleName() + "." + methodName();
    }

    public String describe() {
        return key() + " -> " + eventType().getSimpleName();
    }

    @Override
    public String toString() {
        return "EventSubscriber[" + describe() + ']';
    }

}
