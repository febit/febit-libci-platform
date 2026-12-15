/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.job;

import com.fasterxml.jackson.annotation.JsonValue;
import org.febit.lang.Valued;

import org.febit.libci.engine.model.spec.JobSpec;
import org.febit.libci.platform.common.domain.workflow.StageFate;

@lombok.Getter
@lombok.RequiredArgsConstructor
public enum RunWhen implements Valued<String> {

    ON_SUCCESS("on_success"),
    MANUAL("manual"),
    ALWAYS("always"),
    ON_FAILURE("on_failure"),
    DELAYED("delayed"),
    NEVER("never"),
    ;

    @JsonValue
    private final String value;

    public static RunWhen of(JobSpec.When when) {
        return switch (when) {
            case ON_SUCCESS -> ON_SUCCESS;
            case MANUAL -> MANUAL;
            case ALWAYS -> ALWAYS;
            case ON_FAILURE -> ON_FAILURE;
            case DELAYED -> DELAYED;
            case NEVER -> NEVER;
        };
    }

    public boolean shouldSkipByFate(StageFate fate) {
        return switch (fate) {
            case CANCEL -> true;
            case FINE -> switch (this) {
                case ON_FAILURE, NEVER -> true;
                case ON_SUCCESS, ALWAYS, DELAYED, MANUAL -> false;
            };
            case FAIL -> switch (this) {
                case ON_SUCCESS, DELAYED, MANUAL, NEVER -> true;
                case ALWAYS, ON_FAILURE -> false;
            };
        };
    }

    public boolean isOnSuccess() {
        return this == ON_SUCCESS;
    }

    public boolean isManual() {
        return this == MANUAL;
    }

    public boolean isAlways() {
        return this == ALWAYS;
    }

    public boolean isOnFailure() {
        return this == ON_FAILURE;
    }

    public boolean isDelayed() {
        return this == DELAYED;
    }

    public boolean isNever() {
        return this == NEVER;
    }

}
