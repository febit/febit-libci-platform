/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.web;

import org.febit.boot.util.Errors;
import org.febit.lang.protocol.IResponse;
import org.jooq.exception.DataAccessException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import org.febit.libci.platform.boot.util.PersistenceErrors;
import org.febit.libci.platform.boot.util.SqlStates;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestControllerAdvice
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class DataAccessExceptionAdvice {

    @ExceptionHandler(DataAccessException.class)
    public IResponse<Void> onDataAccess(DataAccessException e) {
        if (SqlStates.isUniqueViolation(e)) {
            log.trace("[DB] unique constraint violation", e);
            return PersistenceErrors.PERSISTENCE_DB_UNIQUE_CONFLICT.response(
                    "Value violates a uniqueness constraint, please check the input"
            );
        }
        log.error("[DB] data access failed", e);
        return Errors.SYSTEM.response("Database access failed");
    }
}
