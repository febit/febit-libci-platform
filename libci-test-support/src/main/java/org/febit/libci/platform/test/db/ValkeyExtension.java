/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.test.db;

import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolutionException;
import org.junit.jupiter.api.extension.ParameterResolver;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

public final class ValkeyExtension implements BeforeEachCallback, ParameterResolver {

    private static final GenericContainer<?> VALKEY = ValkeyTestServer.newContainer();

    private static final AtomicReference<ValkeyResources> RESOURCES = new AtomicReference<>();

    private static synchronized StringRedisTemplate template() {
        var current = RESOURCES.get();
        if (current == null) {
            VALKEY.start();
            var configuration = new RedisStandaloneConfiguration(
                    ValkeyTestServer.hostOf(VALKEY),
                    ValkeyTestServer.portOf(VALKEY)
            );
            var created = new LettuceConnectionFactory(configuration);
            created.afterPropertiesSet();
            var createdTemplate = new StringRedisTemplate(created);
            createdTemplate.afterPropertiesSet();
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                created.destroy();
                VALKEY.stop();
            }));
            current = new ValkeyResources(created, createdTemplate);
            RESOURCES.set(current);
        }
        return current.template();
    }

    @Override
    public void beforeEach(ExtensionContext context) {
        template().execute((RedisCallback<Object>) connection -> {
            connection.serverCommands().flushDb();
            return null;
        });
    }

    @Override
    public boolean supportsParameter(ParameterContext parameter, ExtensionContext context) {
        return parameter.getParameter().getType() == StringRedisTemplate.class;
    }

    @Override
    public Object resolveParameter(ParameterContext parameter, ExtensionContext context) {
        var type = parameter.getParameter().getType();
        if (type == StringRedisTemplate.class) {
            return template();
        }
        throw new ParameterResolutionException("Unsupported parameter type: " + type.getName());
    }

    public static LettuceConnectionFactory connectionFactory() {
        template();
        return Objects.requireNonNull(RESOURCES.get()).factory();
    }

    private record ValkeyResources(LettuceConnectionFactory factory, StringRedisTemplate template) {
    }
}
