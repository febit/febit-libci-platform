/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.web;

import org.febit.boot.util.Errors;
import org.jooq.exception.DataAccessException;
import org.jooq.exception.IntegrityConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.postgresql.util.PSQLException;
import org.postgresql.util.PSQLState;

import org.febit.libci.platform.boot.util.PersistenceErrors;

import static org.assertj.core.api.Assertions.assertThat;

class DataAccessExceptionAdviceTest {

    private final DataAccessExceptionAdvice advice = new DataAccessExceptionAdvice();

    @Test
    void mapsAUniqueViolationToConflict() {
        var e = new IntegrityConstraintViolationException("duplicate key", new PSQLException(
                "duplicate key value violates unique constraint", PSQLState.UNIQUE_VIOLATION));

        var response = advice.onDataAccess(e);

        assertThat(response.getStatus()).isEqualTo(409);
        assertThat(response.getCode()).isEqualTo(PersistenceErrors.PERSISTENCE_DB_UNIQUE_CONFLICT.name());
    }

    @Test
    void keepsOtherFailuresAsSystemErrors() {
        var e = new DataAccessException("relation missing", new PSQLException(
                "relation does not exist", PSQLState.UNDEFINED_TABLE));

        var response = advice.onDataAccess(e);

        assertThat(response.getStatus()).isEqualTo(500);
        assertThat(response.getCode()).isEqualTo(Errors.SYSTEM.name());
    }
}
