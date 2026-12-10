/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console;

import org.febit.common.rabbit.delay.RabbitDelayQueue;
import org.mockito.Answers;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import org.febit.libci.platform.common.bus.EventBus;
import org.febit.libci.platform.common.credential.IssuedCredentialUsageRecorder;
import org.febit.libci.platform.console.realtime.trace.JobTraceService;
import org.febit.libci.platform.test.db.PostgresTestServer;

@ActiveProfiles({"local", "local-test"})
@SpringBootTest
@AutoConfigureMockMvc
public abstract class AppTestBase {

    @DynamicPropertySource
    static void realPostgres(DynamicPropertyRegistry registry) {
        var url = PostgresTestServer.instance().jdbcUrl();
        registry.add("spring.datasource.url", () -> url);
        registry.add("spring.datasource.username", () -> "test");
        registry.add("spring.datasource.password", () -> "test");
        registry.add("app.site.ui-base-url", () -> "http://localhost:8060");
    }

    @MockitoBean
    RabbitListenerEndpointRegistry rabbitListeners;

    @MockitoBean
    ConnectionFactory rabbitConnectionFactory;

    @MockitoBean(name = "rabbitDelayQueue")
    RabbitDelayQueue workflowDelayQueue;

    @MockitoBean(name = "webhookRetryDelayQueue")
    RabbitDelayQueue webhookRetryDelayQueue;

    @MockitoBean(answers = Answers.RETURNS_DEEP_STUBS)
    TaskScheduler taskScheduler;

    // Startup-only side effects; no AppTestBase test observes event delivery, trace streaming or usage flushes.
    @MockitoBean
    EventBus eventBus;

    @MockitoBean
    JobTraceService jobTraceService;

    @MockitoBean
    IssuedCredentialUsageRecorder issuedCredentialUsageRecorder;
}
