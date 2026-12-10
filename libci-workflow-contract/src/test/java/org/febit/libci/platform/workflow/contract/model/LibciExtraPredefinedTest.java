/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.model;

import org.junit.jupiter.api.Test;

import org.febit.libci.core.variable.VarDefinedPhase;
import org.febit.libci.core.variable.VarsHeapImpl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;

class LibciExtraPredefinedTest {

    @Test
    void everyConstantIsPredefinedSysPhaseWithNonBlankName() {
        for (var defined : LibciExtraPredefined.values()) {
            assertEquals(VarDefinedPhase.PREDEFINED_SYS, defined.phase());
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
