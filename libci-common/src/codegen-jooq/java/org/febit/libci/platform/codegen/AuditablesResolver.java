/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.codegen;

import org.febit.boot.devkit.jooq.runtime.spi.ImplementsResolver;
import org.febit.boot.devkit.jooq.runtime.util.ColumnUtils;
import org.jooq.codegen.GeneratorStrategy;
import org.jooq.meta.TableDefinition;

public class AuditablesResolver implements ImplementsResolver {

    private static final String CLS_AUDITABLE = "org.febit.libci.platform.common.jooq.LibciAuditable";

    @Override
    public void resolve(Context context) {
        if (!context.isTableDefinition()) {
            return;
        }
        if (context.mode() != GeneratorStrategy.Mode.POJO) {
            return;
        }
        var table = (TableDefinition) context.def();
        auditableModel(table, context);
    }

    private void auditableModel(TableDefinition table, Context context) {
        if (ColumnUtils.isInstant(table, "created_at")
                && ColumnUtils.isInstant(table, "updated_at")
                && ColumnUtils.isString(table, "created_by")
                && ColumnUtils.isString(table, "updated_by")
        ) {
            context.addImpl(CLS_AUDITABLE);
        }
    }

}
