/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.systeminfo;

import org.febit.lang.IEnumNameValued;

@lombok.Getter
@lombok.RequiredArgsConstructor
public enum SystemInfoValueType implements IEnumNameValued {

    AUTO,
    STRING,
    NUMBER,
    /**
     * Percentage, already in percent units (0..100).
     */
    PERCENT,
    BOOLEAN,
    URL,
    /**
     * Byte count, not a byte array.
     */
    BYTES,
    /**
     * Milliseconds as a plain number.
     */
    DURATION,
    /**
     * ISO-8601 date/time/date-time; date-time is shown in the viewer's zone, date and time as-is (no zone to convert).
     */
    DATETIME,
    /**
     * Free-form text whose line breaks matter.
     */
    MULTILINE,
    /**
     * Enumerated entries, one per line.
     */
    LIST,
    SECRET,
    ;
}
