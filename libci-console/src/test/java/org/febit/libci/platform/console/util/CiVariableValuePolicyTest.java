/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.util;

import org.febit.lang.protocol.BusinessException;
import org.junit.jupiter.api.Test;

import org.febit.libci.platform.console.model.ci.CiVariableVO;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CiVariableValuePolicyTest {

    @Test
    void rejectsUnmaskingHiddenVariable() {
        var vo = new CiVariableVO();
        vo.setIsHidden(true);

        assertThrows(BusinessException.class, () -> CiVariableValuePolicy.rejectRevealOfHidden(vo, true));
    }

    @Test
    void allowsUnmaskingVisibleVariable() {
        var visible = new CiVariableVO();
        visible.setIsHidden(false);
        var hidden = new CiVariableVO();
        hidden.setIsHidden(true);

        assertDoesNotThrow(() -> CiVariableValuePolicy.rejectRevealOfHidden(visible, true));
        assertDoesNotThrow(() -> CiVariableValuePolicy.rejectRevealOfHidden(hidden, false));
    }
}
