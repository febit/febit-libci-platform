/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.stage;

import com.fasterxml.jackson.annotation.JsonValue;
import org.febit.lang.Valued;

@lombok.Getter
@lombok.RequiredArgsConstructor
public enum StageStatus implements Valued<String> {

    WAITING("waiting"),
    RUNNING("running"),
    CANCELING("canceling"),

    SKIPPED("skipped"),
    CANCELED("canceled"),
    FAILED("failed"),
    SUCCESS("success"),
    ;

    @JsonValue
    private final String value;

    public boolean isTerminal() {
        return switch (this) {
            case WAITING, RUNNING, CANCELING -> false;
            case SKIPPED, CANCELED, FAILED, SUCCESS -> true;
        };
    }
}
