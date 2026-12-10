/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.component;

import org.springframework.stereotype.Component;

import org.febit.libci.platform.runner.coordinator.config.VariableMaskingProps;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Collectors;

@Slf4j
@Component
public class VariableMasker {

    @Nullable
    private final Pattern keyPattern;

    public VariableMasker(VariableMaskingProps props) {
        this.keyPattern = compile(props.keyPatterns());
    }

    @Nullable
    private static Pattern compile(List<String> expressions) {
        if (expressions.isEmpty()) {
            log.debug("[Mask] No variable key pattern configured");
            return null;
        }

        for (var expression : expressions) {
            try {
                Pattern.compile(expression);
            } catch (PatternSyntaxException e) {
                log.error("[Mask] Invalid variable key pattern: expression={}", expression, e);
                throw new IllegalStateException(
                        "Invalid app.runner.masking.key-patterns expression: " + expression, e);
            }
        }

        var joined = expressions.stream()
                .map(expression -> "(?:" + expression + ")")
                .collect(Collectors.joining("|"));
        var compiled = Pattern.compile(joined);
        log.debug("[Mask] Variable key patterns compiled count={} pattern={}", expressions.size(), joined);
        return compiled;
    }

    public boolean isEmpty() {
        return keyPattern == null;
    }

    public boolean shouldMask(String key) {
        return keyPattern != null && keyPattern.matcher(key).find();
    }
}
