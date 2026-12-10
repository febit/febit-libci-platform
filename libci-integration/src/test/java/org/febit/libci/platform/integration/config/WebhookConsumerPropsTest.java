/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.integration.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.bind.PropertySourcesPlaceholdersResolver;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.env.MockEnvironment;

import org.febit.libci.platform.webhook.config.WebhookConsumerProps;

import java.io.IOException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class WebhookConsumerPropsTest {

    private static final String PREFIX = "app.integration.webhook.trigger.consumer";

    private static final List<String> RESOURCES = List.of(
            "libci-webhook.yml",
            "libci-integration.yml"
    );

    @Test
    void consumerParamsFollowTheDefaultFactory() throws IOException {
        var props = bind();

        assertThat(props.concurrency()).isEqualTo(4);
        assertThat(props.prefetch()).isEqualTo(10);
        assertThat(props.missingQueuesFatal()).isFalse();
    }

    private static WebhookConsumerProps bind() throws IOException {
        var environment = new MockEnvironment();
        var loader = new YamlPropertySourceLoader();
        for (var resource : RESOURCES) {
            for (var source : loader.load(resource, new ClassPathResource(resource))) {
                environment.getPropertySources().addLast(source);
            }
        }
        var binder = new Binder(
                ConfigurationPropertySources.get(environment),
                new PropertySourcesPlaceholdersResolver(environment)
        );
        return binder.bind(PREFIX, Bindable.of(WebhookConsumerProps.class))
                .orElseThrow(() -> new IllegalStateException("webhook consumer props not bound"));
    }
}
