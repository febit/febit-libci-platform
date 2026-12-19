/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;

class WorkflowErrorsTest {

    @Test
    void allStatusesAreValidHttp() {
        for (var e : WorkflowErrors.values()) {
            assertThat(e.getStatus())
                    .as("code=%s", e.name())
                    .isBetween(100, 599);
        }
    }

    @Test
    void inputsVarRequiredIsBadRequest() {
        assertEquals(400, WorkflowErrors.WORKFLOW_PLAN_INPUTS_VAR_REQUIRED.getStatus());
    }
}
