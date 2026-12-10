/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.config;

import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.common.domain.git.GitInstanceKind;
import org.febit.libci.platform.common.domain.git.event.*;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class WebhookRoutingTest {

    private static GitEvent event(GitInstanceKind provider, GitEventKind action) {
        var context = EventContext.builder()
                .traceId(UUID.randomUUID())
                .deliveryId("delivery-1")
                .version("1.0")
                .provider(provider)
                .repository(Repository.builder()
                        .id(9101L)
                        .fullPath("group/repo")
                        .defaultBranch("main")
                        .visibility(RepoVisibility.PUBLIC)
                        .build()
                )
                .sender(EventActor.builder().id(1L).login("alice").build())
                .action(action)
                .protectedContext(false)
                .build();
        return MergeRequestEvent.builder().context(context)
                .target(new Ref("refs/heads/main", "s")).source(new Ref("refs/heads/feat", "s")).build();
    }

    @TableTest("""
        Scenario                       | provider  | action               | expectRoutingKey
        gitlab ce push                 | GITLAB_CE | PUSH                 | gitlab_ce.push
        gitlab ce merge request opened | GITLAB_CE | MERGE_REQUEST_OPENED | gitlab_ce.merge_request_opened
        gitea ce push                  | GITEA_CE  | PUSH                 | gitea_ce.push
        gitea ce merge request opened  | GITEA_CE  | MERGE_REQUEST_OPENED | gitea_ce.merge_request_opened
        """)
    void routingKey(GitInstanceKind provider, GitEventKind action, String expectRoutingKey) {
        assertThat(WebhookRouting.routingKey(provider, action))
                .as("provider=%s action=%s", provider, action)
                .isEqualTo(expectRoutingKey);
    }

    @Test
    void unsupportedProviderThrows() {
        assertThrows(IllegalArgumentException.class, () -> WebhookRouting.routingKey(GitInstanceKind.OTHERS, GitEventKind.PUSH));
    }

    @Test
    void routingConstants() {
        assertThat(WebhookRouting.TRIGGER_EXCHANGE)
                .isEqualTo("libci.integration.webhook.pipeline.trigger.ex");
        assertThat(WebhookRouting.BINDING_KEY_ALL).isEqualTo("#");
    }

    @Test
    void headerConstants() {
        assertThat(WebhookHeaders.HEADER_PROVIDER).isEqualTo("x-libci-provider");
        assertThat(WebhookHeaders.HEADER_ACTION).isEqualTo("x-libci-action");
        assertThat(WebhookHeaders.HEADER_TRIGGER_RK).isEqualTo("x-libci-trigger-rk");
        assertThat(WebhookHeaders.HEADER_RETRY).isEqualTo("x-libci-retry");
    }

    @Test
    void beanNameConstants() {
        assertThat(WebhookBeanNames.TRIGGER_EXCHANGE_BEAN_NAME).isEqualTo("webhookTriggerExchange");
        assertThat(WebhookBeanNames.PIPELINE_TRIGGER_QUEUE_BEAN_NAME).isEqualTo("pipelineTriggerQueue");
        assertThat(WebhookBeanNames.TRIGGER_DLX_EXCHANGE_BEAN_NAME).isEqualTo("webhookTriggerDlxExchange");
        assertThat(WebhookBeanNames.PIPELINE_TRIGGER_DLQ_BEAN_NAME).isEqualTo("pipelineTriggerDlq");
        assertThat(WebhookBeanNames.TRIGGER_PARKING_EXCHANGE_BEAN_NAME).isEqualTo("webhookTriggerParkingExchange");
        assertThat(WebhookBeanNames.TRIGGER_PARKING_QUEUE_BEAN_NAME).isEqualTo("webhookTriggerParkingQueue");
        assertThat(WebhookBeanNames.RETRY_DELAY_QUEUE_BEAN_NAME).isEqualTo("webhookRetryDelayQueue");
        assertThat(WebhookBeanNames.LISTENER_CONTAINER_FACTORY_BEAN_NAME)
                .isEqualTo("webhookListenerContainerFactory");
        assertThat(WebhookBeanNames.TRIGGER_RABBIT_TEMPLATE_BEAN_NAME).isEqualTo("webhookTriggerRabbitTemplate");
    }
}
