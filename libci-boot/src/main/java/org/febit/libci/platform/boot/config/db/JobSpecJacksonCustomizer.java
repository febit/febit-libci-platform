/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.config.db;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

import org.febit.libci.engine.model.spec.JobSpec;
import org.febit.libci.platform.common.jackson.SnakeCaseNamingMixin;

@Configuration(proxyBeanMethods = false)
public class JobSpecJacksonCustomizer implements JsonMapperBuilderCustomizer {

    @Override
    public void customize(JsonMapper.Builder builder) {
        builder.addMixIn(JobSpec.class, SnakeCaseNamingMixin.class);
    }
}
