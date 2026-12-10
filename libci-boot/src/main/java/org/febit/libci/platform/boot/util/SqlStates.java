/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.util;

import org.jooq.exception.DataAccessException;
import org.postgresql.util.PSQLState;

import lombok.experimental.UtilityClass;
import org.jspecify.annotations.Nullable;

import java.sql.SQLException;

@UtilityClass
public class SqlStates {

    public static boolean isUniqueViolation(@Nullable Throwable e) {
        return hasState(e, PSQLState.UNIQUE_VIOLATION.getState(), null);
    }

    public static boolean isUniqueViolation(@Nullable Throwable e, String constraint) {
        return hasState(e, PSQLState.UNIQUE_VIOLATION.getState(), constraint);
    }

    private static boolean hasState(@Nullable Throwable e, String state, @Nullable String constraint) {
        for (var cur = e; cur != null; ) {
            if (cur instanceof SQLException sql && state.equals(sql.getSQLState())
                    && (constraint == null || mentions(cur, constraint))) {
                return true;
            }
            if (cur instanceof DataAccessException jooq && state.equals(jooq.sqlState()) && constraint == null) {
                return true;
            }
            var cause = cur.getCause();
            cur = cause == cur ? null : cause;
        }
        return false;
    }

    private static boolean mentions(@Nullable Throwable e, String text) {
        for (var cur = e; cur != null; ) {
            var message = cur.getMessage();
            if (message != null && message.contains(text)) {
                return true;
            }
            var cause = cur.getCause();
            cur = cause == cur ? null : cause;
        }
        return false;
    }
}
