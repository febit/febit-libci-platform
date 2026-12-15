/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.model;

import org.junit.jupiter.api.Test;

import org.febit.libci.engine.var.VarOrigin;
import org.febit.libci.engine.var.VarsHeapImpl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;

class LibciExtraPredefinedTest {

    @Test
    void everyConstantIsPredefinedSysPhaseWithNonBlankName() {
        for (var defined : LibciExtraPredefined.values()) {
            assertEquals(VarOrigin.PREDEFINED_SYS, defined.origin());
            assertThat(defined.name()).isNotBlank();
        }
    }

    @Test
    void gitRepoIdKeepsVariableNameContract() {
        assertEquals("LIBCI_GIT_REPO_ID", LibciExtraPredefined.LIBCI_GIT_REPO_ID.name());
    }

    @Test
    void gitRepoIdRoundTripsAsId() {
        var vars = VarsHeapImpl.create();
        Long id = 9101L;
        LibciExtraPredefined.LIBCI_GIT_REPO_ID.set(vars, id.toString());
        assertEquals(id, LibciExtraPredefined.LIBCI_GIT_REPO_ID.requireLong(vars));
    }
}
