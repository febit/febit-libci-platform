/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.bus;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.context.ApplicationContext;
import org.springframework.context.event.ContextRefreshedEvent;

import org.febit.libci.platform.common.bus.AppEvent;
import org.febit.libci.platform.common.bus.OnAppEvent;
import org.febit.libci.platform.common.web.RequestIdKeys;

import java.util.List;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EventBusImplTest {

    private static ApplicationContext contextOf(Object... beans) {
        var context = mock(ApplicationContext.class);
        var names = new String[beans.length];
        for (int i = 0; i < beans.length; i++) {
            names[i] = "bean-" + i;
            when(context.getBean(names[i])).thenReturn(beans[i]);
        }
        when(context.getBeanDefinitionNames()).thenReturn(names);
        return context;
    }

    private static void init(EventBusImpl bus, Object... beans) {
        bus.init(new ContextRefreshedEvent(contextOf(beans)));
    }

    @Test
    void publishesToAnnotatedMethod() {
        var bus = new EventBusImpl();
        var subscriber = new SampleSubscriber();
        init(bus, subscriber);

        var event = new SampleEvent("one");
        bus.publish(event).join();

        assertThat(subscriber.received).containsExactly(event);
        assertThat(bus.subscribers())
                .containsEntry("SampleEvent", List.of("SampleSubscriber.onSample"));
    }

    @Test
    void groupsSubscribersByEventType() {
        var bus = new EventBusImpl();

        init(bus, new SampleSubscriber(), new AnotherSampleSubscriber());

        assertThat(bus.subscribers()).containsOnlyKeys("SampleEvent");
        assertThat(bus.subscribers().get("SampleEvent"))
                .containsExactly("AnotherSampleSubscriber.onSample", "SampleSubscriber.onSample");
    }

    @Test
    void namesProxiedSubscriberByTargetClass() {
        var bus = new EventBusImpl();
        var target = new SampleSubscriber();

        init(bus, new ProxyFactory(target).getProxy());

        assertThat(bus.subscribers()).containsEntry("SampleEvent", List.of("SampleSubscriber.onSample"));
    }

    @Test
    void publishWithoutMatchingSubscriberCompletes() {
        var bus = new EventBusImpl();
        var subscriber = new SampleSubscriber();
        init(bus, subscriber);

        bus.publish(new OtherEvent(1)).join();

        assertThat(subscriber.received).isEmpty();
    }

    @Test
    void subscriberFailureFailsPublish() {
        var bus = new EventBusImpl();
        init(bus, new ExplodingSubscriber());

        var future = bus.publish(new SampleEvent("one"));

        assertThatThrownBy(future::join)
                .isInstanceOf(CompletionException.class)
                .hasMessageContaining("boom");
    }

    @Test
    void errorLogCarriesPublishingRequestId() {
        var bus = new EventBusImpl();
        init(bus, new ExplodingSubscriber());
        var logger = (Logger) LoggerFactory.getLogger(EventBusImpl.class);
        var appender = new ListAppender<ILoggingEvent>();
        appender.start();
        logger.addAppender(appender);
        try {
            MDC.put(RequestIdKeys.MDC_KEY, "bus-1");

            assertThatThrownBy(() -> bus.publish(new SampleEvent("one")).join())
                    .isInstanceOf(CompletionException.class);

            assertThat(appender.list)
                    .anySatisfy(event -> assertThat(event.getMDCPropertyMap())
                            .containsEntry(RequestIdKeys.MDC_KEY, "bus-1"));
        } finally {
            logger.detachAppender(appender);
            MDC.clear();
        }
    }

    @Test
    void rejectsPublishBeforeInit() {
        var bus = new EventBusImpl();

        assertThatThrownBy(() -> bus.publish(new SampleEvent("one")))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("EventBus not initialized");
    }

    @Test
    void rejectsAnnotatedMethodWithoutExactlyOneParameter() {
        var bus = new EventBusImpl();

        assertThatThrownBy(() -> init(bus, new TwoParameterSubscriber()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("exactly 1 parameter");
    }

    @Test
    void rejectsAnnotatedMethodWithNonEventParameter() {
        var bus = new EventBusImpl();

        assertThatThrownBy(() -> init(bus, new WrongParameterTypeSubscriber()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("AppEvent subtype");
    }

    @Test
    void ignoresBeansWithoutAnnotatedMethods() {
        var bus = new EventBusImpl();

        init(bus, new UnannotatedBean());

        assertThat(bus.subscribers()).isEmpty();
    }

    @Test
    void deduplicatesSameInstanceAcrossBeanNames() {
        var bus = new EventBusImpl();
        var shared = new SampleSubscriber();
        var context = mock(ApplicationContext.class);
        when(context.getBeanDefinitionNames()).thenReturn(new String[]{"a", "b"});
        when(context.getBean("a")).thenReturn(shared);
        when(context.getBean("b")).thenReturn(shared);

        bus.init(new ContextRefreshedEvent(context));

        assertThat(bus.subscribers()).hasSize(1);
    }

    @Test
    void ignoresUnannotatedBeanAlongsideSubscriber() {
        var bus = new EventBusImpl();

        init(bus, new UnannotatedBean(), new SampleSubscriber());

        assertThat(bus.subscribers().keySet())
                .containsExactly("SampleEvent");
    }

    record SampleEvent(String name) implements AppEvent {
    }

    record OtherEvent(int value) implements AppEvent {
    }

    public static class SampleSubscriber {
        final List<AppEvent> received = new CopyOnWriteArrayList<>();

        @OnAppEvent
        public void onSample(SampleEvent event) {
            received.add(event);
        }
    }

    public static class AnotherSampleSubscriber {
        @OnAppEvent
        public void onSample(SampleEvent event) {
        }
    }

    public static class ExplodingSubscriber {
        @OnAppEvent
        public void onSample(SampleEvent event) {
            throw new IllegalStateException("boom");
        }
    }

    public static class TwoParameterSubscriber {
        @OnAppEvent
        public void onSample(SampleEvent event, String extra) {
        }
    }

    public static class WrongParameterTypeSubscriber {
        @OnAppEvent
        public void onSample(String notEvent) {
        }
    }

    public static class UnannotatedBean {
        public void onSample(SampleEvent event) {
        }
    }
}
