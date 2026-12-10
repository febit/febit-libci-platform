/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.bus;

import org.febit.lang.UncheckedException;
import org.febit.lang.pubsub.SubscriberManager;
import org.springframework.aop.support.AopUtils;
import org.springframework.context.ApplicationContext;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.bus.AppEvent;
import org.febit.libci.platform.common.bus.EventBus;
import org.febit.libci.platform.common.bus.OnAppEvent;
import org.febit.libci.platform.common.util.MdcScope;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.lang.invoke.MethodHandles;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.stream.Stream;

@Slf4j
@Component
public class EventBusImpl implements EventBus {

    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    @Nullable
    private volatile SubscriberManager<EventSubscriber, AppEvent> manager = null;

    private volatile List<EventSubscriber> subscribers = List.of();

    @SuppressWarnings("unchecked")
    private static List<EventSubscriber> scanSubscribers(ApplicationContext context) throws IllegalAccessException {
        var subscribers = new ArrayList<EventSubscriber>();
        var dedup = Collections.newSetFromMap(new IdentityHashMap<>());
        for (var beanName : context.getBeanDefinitionNames()) {
            var bean = context.getBean(beanName);
            if (!dedup.add(bean)) {
                continue;
            }

            var clazz = AopUtils.getTargetClass(bean);
            var methods = Stream.of(clazz.getDeclaredMethods())
                    .filter(m -> m.isAnnotationPresent(OnAppEvent.class))
                    .toList();
            if (methods.isEmpty()) {
                continue;
            }
            methods.forEach(EventBusImpl::validate);

            var lookup = MethodHandles.privateLookupIn(clazz, MethodHandles.lookup());
            for (var method : methods) {
                var handle = lookup.unreflect(method);
                var eventType = (Class<AppEvent>) method.getParameterTypes()[0];
                subscribers.add(new EventSubscriber(bean, clazz, handle, eventType, method.getName()));
            }
            log.debug("[Bus] Scanned bean={} got subscribers={}", beanName, methods.size());
        }

        log.info("[Bus] Scanned beans={} got subscribers={}", dedup.size(), subscribers.size());
        return subscribers;
    }

    private static void validate(Method method) {
        var params = method.getParameters();
        if (params.length != 1) {
            throw new IllegalStateException(
                    "@OnAppEvent method must have exactly 1 parameter: " + method
            );
        }
        if (!AppEvent.class.isAssignableFrom(params[0].getType())) {
            throw new IllegalStateException(
                    "@OnAppEvent method parameter must be an AppEvent subtype: " + method
            );
        }
    }

    @EventListener(ContextRefreshedEvent.class)
    void init(ContextRefreshedEvent event) {
        List<EventSubscriber> subscribers;
        try {
            subscribers = scanSubscribers(event.getApplicationContext());
        } catch (IllegalAccessException e) {
            throw new UncheckedException(e);
        }
        if (log.isInfoEnabled()) {
            log.info("[Bus] subscribers={}", subscribers.size());
            for (var subscriber : subscribers) {
                log.info("[Bus]   - {}", subscriber.describe());
            }
        }
        this.manager = SubscriberManager.create(subscribers);
        this.subscribers = subscribers;
    }

    @Override
    public CompletableFuture<Void> publish(AppEvent event) {
        Objects.requireNonNull(manager, "EventBus not initialized");
        var subscribers = manager.resolve(event);
        if (subscribers.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        }
        var futures = new CompletableFuture<?>[subscribers.size()];
        for (int i = 0; i < subscribers.size(); i++) {
            var s = subscribers.get(i);
            var logError = MdcScope.wrap((Consumer<Throwable>) ex -> log.error(
                    "[Bus] Exception while handling {} error={}",
                    s.describe(), ex.getMessage(), ex
            ));
            futures[i] = CompletableFuture
                    .runAsync(MdcScope.wrap(() -> s.onEvent(event)), executor)
                    .whenComplete((v, ex) -> {
                        if (ex != null) {
                            logError.accept(ex);
                        }
                    });
        }
        return CompletableFuture.allOf(futures);
    }

    @Override
    public Map<String, List<String>> subscribers() {
        var index = new TreeMap<String, List<String>>();
        for (var subscriber : subscribers) {
            index.computeIfAbsent(
                            subscriber.eventType().getSimpleName(),
                            event -> new ArrayList<>()
                    )
                    .add(subscriber.key());
        }
        index.values().forEach(Collections::sort);
        return index;
    }

}
