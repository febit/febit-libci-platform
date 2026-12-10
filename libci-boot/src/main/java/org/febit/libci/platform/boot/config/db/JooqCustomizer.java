/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.config.db;

import org.jooq.SQLDialect;
import org.jooq.impl.DefaultConfiguration;
import org.jooq.jpa.extensions.DefaultAnnotatedPojoMemberProvider;
import org.springframework.boot.jooq.autoconfigure.DefaultConfigurationCustomizer;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class JooqCustomizer implements DefaultConfigurationCustomizer {

    @Override
    public void customize(DefaultConfiguration conf) {
        conf.set(new DefaultAnnotatedPojoMemberProvider());
        conf.settings()
                .withParseDialect(SQLDialect.POSTGRES)
                .withInterpreterDialect(SQLDialect.POSTGRES)
                .withRenderCatalog(false)
                .withRenderSchema(true);
    }
}
