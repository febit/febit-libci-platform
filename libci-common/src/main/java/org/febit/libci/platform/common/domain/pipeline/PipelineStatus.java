/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.pipeline;

import com.fasterxml.jackson.annotation.JsonValue;
import org.febit.lang.Valued;

@lombok.Getter
@lombok.RequiredArgsConstructor
public enum PipelineStatus implements Valued<String> {

    CREATED("created"),
    RUNNING("running"),
    RETRY_RESETTING("retry_resetting"),
    CANCELING("canceling"),

    SUCCESS("success"),
    FAILED("failed"),
    CANCELED("canceled"),
    ;

    @JsonValue
    private final String value;

    public boolean isTerminal() {
        return switch (this) {
            case CREATED, RUNNING, RETRY_RESETTING, CANCELING -> false;
            case SUCCESS, FAILED, CANCELED -> true;
        };
    }
}
