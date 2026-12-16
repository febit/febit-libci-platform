/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.workflow;

import org.febit.libci.platform.common.domain.stage.StageStatus;

import lombok.experimental.Accessors;

@lombok.Getter
@Accessors(fluent = true)
@lombok.RequiredArgsConstructor
public enum StageFate {

    FINE(10),
    FAIL(30),
    CANCEL(40),
    ;

    private final int weight;

    public StageFate merge(StageFate other) {
        return weight >= other.weight ? this : other;
    }

    public StageStatus toCompleteStatus() {
        return switch (this) {
            case FINE -> StageStatus.SUCCESS;
            case FAIL -> StageStatus.FAILED;
            case CANCEL -> StageStatus.CANCELED;
        };
    }
}
