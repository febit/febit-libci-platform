/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.codegen;

import org.febit.boot.devkit.jooq.runtime.spi.ImplementsResolver;
import org.jooq.codegen.GeneratorStrategy;
import org.jooq.meta.TableDefinition;

public class TraitsImplResolver implements ImplementsResolver {

    private static final String CLS_JOB_ATTEMPT_TRAIT = "org.febit.libci.platform.common.domain.job.JobAttemptTrait";

    @Override
    public void resolve(Context context) {
        if (!context.isTableDefinition()) {
            return;
        }
        if (context.mode() != GeneratorStrategy.Mode.POJO) {
            return;
        }
        var table = (TableDefinition) context.def();

        switch (table.getName()) {
            case "job_attempt" -> context.addImpl(CLS_JOB_ATTEMPT_TRAIT);
            default -> {
            }
        }
    }

}
