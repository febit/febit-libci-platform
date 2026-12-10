/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.util;

import org.febit.boot.util.IErrors;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class IssuedCredentialErrorsTest {

    @Test
    void rotationConflictIsConflictStatus() {
        assertThat(IssuedCredentialErrors.ISSUED_CREDENTIAL_ROTATION_CONFLICT.getStatus()).isEqualTo(409);
    }

    @Test
    void loggerIsInfo() {
        assertThat(IssuedCredentialErrors.ISSUED_CREDENTIAL_ROTATION_CONFLICT.getLogger())
                .isEqualTo(IErrors.Logger.INFO);
    }
}
