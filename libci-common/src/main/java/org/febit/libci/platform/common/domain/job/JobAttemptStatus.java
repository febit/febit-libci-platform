/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.job;

import com.fasterxml.jackson.annotation.JsonValue;
import org.febit.lang.Valued;

@lombok.Getter
@lombok.RequiredArgsConstructor
public enum JobAttemptStatus implements Valued<String> {

    CREATED("created"),

    MANUAL("manual"),
    PENDING("pending"),
    PREPARING("preparing"),
    SCHEDULED("scheduled"),
    DELAYED("delayed"),

    RUNNING("running"),
    CANCELING("canceling"),

    SKIPPED("skipped"),
    CANCELED("canceled"),
    FAILED("failed"),
    SUCCESS("success");

    @JsonValue
    private final String value;

    public boolean isTerminal() {
        return switch (this) {
            case SKIPPED, CANCELED, FAILED, SUCCESS -> true;
            case CREATED, MANUAL, PENDING, PREPARING, SCHEDULED, RUNNING, CANCELING, DELAYED -> false;
        };
    }

    public boolean isSkippable() {
        return switch (this) {
            case CREATED, MANUAL, PENDING, PREPARING, SCHEDULED, DELAYED -> true;
            case RUNNING, CANCELING, SKIPPED, CANCELED, FAILED, SUCCESS -> false;
        };
    }

    /**
     * {@code DELAYED} is cancelable: its trigger message may fire hours later, and leaving it out would keep the
     * parent stage in {@code CANCELING} until then.
     */
    public boolean isCancelable() {
        return switch (this) {
            case CREATED, MANUAL, PENDING, PREPARING, SCHEDULED, DELAYED, RUNNING -> true;
            case CANCELING, SKIPPED, CANCELED, FAILED, SUCCESS -> false;
        };
    }
}
