/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.ci;

import org.febit.lang.IEnumNameValued;
import org.springframework.util.AntPathMatcher;

import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

@lombok.Getter
@lombok.Setter
public class ProtectedRef {

    private static final AntPathMatcher ANT_PATH_MATCHER = new AntPathMatcher();

    @Size(max = 512)
    private String pattern;
    private MatchType matchType = MatchType.EXACT;

    public enum MatchType implements IEnumNameValued {

        EXACT,
        PREFIX,
        ANT,
        REGEX,
        ;
    }

    public boolean matches(String ref) {
        if (pattern == null || pattern.isEmpty()) {
            return false;
        }
        return switch (matchType) {
            case EXACT -> pattern.equals(ref);
            case PREFIX -> ref.startsWith(pattern);
            case ANT -> ANT_PATH_MATCHER.match(pattern, ref);
            case REGEX -> ref.matches(pattern);
        };
    }

    /**
     * @return {@code null} when usable, otherwise the reason
     */
    @Nullable
    public String patternProblem() {
        if (pattern == null || pattern.isBlank()) {
            return null;
        }
        if (!pattern.equals(pattern.strip())) {
            return "pattern must not start or end with whitespace";
        }
        return regexProblem();
    }

    public boolean hasInvalidRegex() {
        return regexProblem() != null;
    }

    @Nullable
    private String regexProblem() {
        if (pattern == null || pattern.isBlank() || matchType != MatchType.REGEX) {
            return null;
        }
        try {
            Pattern.compile(pattern);
            return null;
        } catch (PatternSyntaxException e) {
            return "invalid regex: " + e.getDescription();
        }
    }

    public static void validate(String field, @Nullable List<ProtectedRef> rules) {
        if (rules == null) {
            return;
        }
        for (int i = 0; i < rules.size(); i++) {
            var rule = rules.get(i);
            var problem = rule.patternProblem();
            if (problem != null) {
                throw new IllegalArgumentException("%s[%d] %s: [%s]".formatted(field, i, problem, rule.getPattern()));
            }
        }
    }
}
