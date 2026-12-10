/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.config.db;

import org.jooq.SQLDialect;
import org.jooq.impl.DefaultConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JooqCustomizerTest {

    @Test
    void configuresPostgresDialectAndRendering() {
        var conf = new DefaultConfiguration();
        new JooqCustomizer().customize(conf);

        assertEquals(SQLDialect.POSTGRES, conf.settings().getParseDialect());
        assertEquals(SQLDialect.POSTGRES, conf.settings().getInterpreterDialect());
        assertFalse(conf.settings().isRenderCatalog());
        assertTrue(conf.settings().isRenderSchema());
    }
}
