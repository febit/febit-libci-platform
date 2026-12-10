/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.activity;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.operation.OperationAction;
import org.febit.libci.platform.common.domain.operation.OperationOutcome;
import org.febit.libci.platform.common.domain.operation.OperationSeverity;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

class ProjectActivityTypeTest {

    @Test
    void everyConstantHasConsistentFields() {
        for (var type : ProjectActivityType.values()) {
            assertThat(type.objectType()).isNotNull();
            assertThat(type.action()).isNotNull();
            assertThat(type.outcome()).isNotNull();
            assertThat(type.severity()).isNotNull();
        }
    }

    @Test
    void projectConstantsTargetProject() {
        for (var type : ProjectActivityType.values()) {
            if (type.name().startsWith("PROJECT_")) {
                assertThat(type.objectType())
                        .as("type=%s", type)
                        .isEqualTo(ProjectActivityObjectType.PROJECT);
            }
        }
    }

    @Test
    void failureStatusMapsToFailureConstants() {
        assertThat(ProjectActivityType.PIPELINE_FAILED.outcome()).isEqualTo(OperationOutcome.FAILURE);
        assertThat(ProjectActivityType.PIPELINE_CANCELED.outcome()).isEqualTo(OperationOutcome.FAILURE);
        assertThat(ProjectActivityType.JOB_MANUAL_REJECTED.outcome()).isEqualTo(OperationOutcome.FAILURE);
        assertThat(ProjectActivityType.JOB_CANCELED.outcome()).isEqualTo(OperationOutcome.FAILURE);
        assertThat(ProjectActivityType.MEMBER_REMOVED.outcome()).isEqualTo(OperationOutcome.SUCCESS);
    }

    @Test
    void projectDeletedIsAnElevatedDelete() {
        assertThat(ProjectActivityType.PROJECT_DELETED.objectType())
                .isEqualTo(ProjectActivityObjectType.PROJECT);
        assertThat(ProjectActivityType.PROJECT_DELETED.action()).isEqualTo(OperationAction.DELETE);
        assertThat(ProjectActivityType.PROJECT_DELETED.outcome()).isEqualTo(OperationOutcome.SUCCESS);
        assertThat(ProjectActivityType.PROJECT_DELETED.severity()).isEqualTo(OperationSeverity.ELEVATED);
    }

    @Test
    void criticalSeverityIsOnlyPipelineFailed() {
        long criticalCount = Arrays.stream(ProjectActivityType.values())
                .filter(t -> t.severity() == OperationSeverity.CRITICAL)
                .count();
        assertThat(criticalCount).isEqualTo(1);
        assertThat(ProjectActivityType.PIPELINE_FAILED.severity()).isEqualTo(OperationSeverity.CRITICAL);
    }
}
