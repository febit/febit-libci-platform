/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.util.h2;

import java.sql.PreparedStatement;
import java.sql.SQLException;

/**
 * Binds each SQL {@code ?} with its value; a hand-written index must never be passed instead.
 */
@FunctionalInterface
public interface Binding {

    void apply(PreparedStatement ps, int idx) throws SQLException;
}
