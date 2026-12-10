/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.util.h2;

import java.sql.Connection;
import java.sql.SQLException;

@FunctionalInterface
public interface Tx<T> {

    T run(Connection conn) throws SQLException;
}
