/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab.config;

import org.febit.lang.jackson.JacksonStandard;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.json.JsonMapper;

import lombok.experimental.UtilityClass;

@UtilityClass
class JsonMapperHolder {

    static final JsonMapper MAPPER = JacksonStandard.standard(JsonMapper.builder())
            .propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
            .build();
}
