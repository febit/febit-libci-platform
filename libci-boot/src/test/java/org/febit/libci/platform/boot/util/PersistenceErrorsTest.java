/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.util;

import org.febit.boot.util.IErrors;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PersistenceErrorsTest {

    @Test
    void uniqueConflictIsConflictStatus() {
        assertThat(PersistenceErrors.PERSISTENCE_DB_UNIQUE_CONFLICT.getStatus()).isEqualTo(409);
    }

    @Test
    void loggerIsInfo() {
        assertThat(PersistenceErrors.PERSISTENCE_DB_UNIQUE_CONFLICT.getLogger())
                .isEqualTo(IErrors.Logger.INFO);
    }
}
