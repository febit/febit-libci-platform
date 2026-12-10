/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.config;

import org.springframework.boot.context.properties.ConfigurationPropertiesBinding;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;

import org.febit.libci.platform.common.security.SecretString;

@Configuration(proxyBeanMethods = false)
public class SecretStringConfig {

    @Bean
    @ConfigurationPropertiesBinding
    public Converter<String, SecretString> secretStringConverter() {
        return SecretString::ofNullable;
    }
}
