/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.codegen;

import org.febit.boot.devkit.jooq.runtime.spi.OutputNameResolver;
import org.jooq.meta.Definition;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;

@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class OutputNameResolverImpl implements OutputNameResolver {

    private static String removeTablePrefix(String name) {
        return name.replaceAll("^(?i)t_", "");
    }

    @Override
    public String resolve(Definition definition) {
        return removeTablePrefix(
                definition.getOutputName()
        );
    }
}
