/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.git;

import org.febit.libci.platform.common.domain.ci.ProtectedRef;

import lombok.experimental.UtilityClass;
import org.jspecify.annotations.Nullable;

import java.util.List;

@UtilityClass
public class RefMatcher {

    public enum Classification {
        INCLUDE,
        EXCLUDE,
        NONE,
    }

    public static Classification classify(
            @Nullable List<ProtectedRef> includes,
            @Nullable List<ProtectedRef> excludes,
            String ref
    ) {
        if (matchesAnyRule(excludes, ref)) {
            return Classification.EXCLUDE;
        }
        var configured = configuredRules(includes);
        if (configured.isEmpty() || matchesAnyRule(configured, ref)) {
            return Classification.INCLUDE;
        }
        return Classification.NONE;
    }

    public static boolean matchesRef(
            @Nullable List<ProtectedRef> includes,
            @Nullable List<ProtectedRef> excludes,
            String ref
    ) {
        return classify(includes, excludes, ref) == Classification.INCLUDE;
    }

    public static boolean matchesAnyRule(@Nullable List<ProtectedRef> rules, String ref) {
        return configuredRules(rules).stream().anyMatch(rule -> rule.matches(ref));
    }

    public static List<ProtectedRef> configuredRules(@Nullable List<ProtectedRef> rules) {
        return rules == null ? List.of() : rules.stream()
                .filter(rule -> rule.getPattern() != null && !rule.getPattern().isBlank())
                .toList();
    }
}
