/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.config;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FlywayPropsTest {

    @Test
    void defaultsNullModeToValidate() {
        assertThat(new FlywayProps(null).mode()).isEqualTo(FlywayProps.Mode.VALIDATE);
    }

    @Test
    void preservesExplicitMode() {
        assertThat(new FlywayProps(FlywayProps.Mode.MIGRATE).mode()).isEqualTo(FlywayProps.Mode.MIGRATE);
        assertThat(new FlywayProps(FlywayProps.Mode.NOOP).mode()).isEqualTo(FlywayProps.Mode.NOOP);
    }
}
