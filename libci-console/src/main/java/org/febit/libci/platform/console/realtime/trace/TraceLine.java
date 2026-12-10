/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime.trace;

/**
 * {@code text} is raw: ANSI escapes and the LF terminator are preserved.
 * LF alone ends a line; a CR inside {@code text} is in-line control (cursor home), never a line break.
 */
public record TraceLine(
        String text
) {
}
