/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.ci;

import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class ProtectedRefTest {

    private static ProtectedRef rule(String pattern, ProtectedRef.MatchType matchType) {
        var ref = new ProtectedRef();
        ref.setPattern(pattern);
        ref.setMatchType(matchType);
        return ref;
    }

    @TableTest("""
            Scenario                              | pattern    | matchType | ref          | expectMatch
            exact requires full equality          | main       | EXACT     | main         | true
            exact rejects trailing slash          | main       | EXACT     | main/        | false
            exact rejects prefix                  | main       | EXACT     | main2        | false
            prefix matches starting with          | feature/   | PREFIX    | feature/x    | true
            prefix rejects without trailing slash | feature/   | PREFIX    | feature      | false
            ant matches subpath                   | release/** | ANT       | release/1.0  | true
            ant rejects non-matching prefix       | release/** | ANT       | release1/1.0 | false
            regex matches pattern                 | v\\d+\\..* | REGEX     | v2.3         | true
            regex rejects non-matching            | v\\d+\\..* | REGEX     | vx           | false
            null pattern never matches            |            | EXACT     | main         | false
            empty pattern never matches           | ""         | EXACT     | main         | false
            """)
    void matchesRef(String pattern, ProtectedRef.MatchType matchType, String ref, boolean expectMatch) {
        assertThat(rule(pattern, matchType).matches(ref))
                .as("pattern=%s type=%s ref=%s", pattern, matchType, ref)
                .isEqualTo(expectMatch);
    }

    @Test
    void defaultMatchTypeIsExact() {
        var ref = new ProtectedRef();
        ref.setPattern("main");
        assertEquals(ProtectedRef.MatchType.EXACT, ref.getMatchType());
        assertTrue(ref.matches("main"));
        assertFalse(ref.matches("main/"));
    }

    /**
     * Locks the Spring {@code AntPathMatcher} semantics the backend applies to refs: segment-scoped {@code *},
     * cross-segment {@code **}, {@code {name}} / {@code {name:regex}} templates, literal bracket escapes, dropped empty
     * tokens, and the trailing-separator rules. Probed against Spring 7.0.10; a Spring upgrade that changes any of
     * them must fail here, because every consumer (and the preview) relies on this shape.
     */
    @TableTest("""
            Scenario                                     | pattern                  | ref                    | expectMatch
            star stays inside one segment                | refs/heads/*             | refs/heads/feature/x   | false
            star matches a single segment                | refs/heads/*             | refs/heads/main        | true
            star and trailing separator quirk            | refs/heads/*             | refs/heads/            | true
            star does not match the bare prefix          | refs/heads/*             | refs/heads             | false
            double star crosses segments                 | refs/heads/**            | refs/heads/feature/x   | true
            double star matches zero segments            | refs/heads/**            | refs/heads             | true
            double star before a trailing separator      | refs/heads/**/           | refs/heads/a           | true
            trailing separator must agree                | refs/heads/main/         | refs/heads/main        | false
            empty tokens are dropped in the pattern      | refs//heads/main         | refs/heads/main        | true
            empty tokens are dropped in the ref          | refs/heads/main          | refs//heads/main       | true
            question mark is one character               | refs/heads/?             | refs/heads/x           | true
            question mark is not two characters          | refs/heads/?             | refs/heads/xy          | false
            variable matches any content of a segment    | refs/heads/{v}           | refs/heads/x           | true
            variable never spans segments                | refs/heads/{v}           | refs/heads/a/b         | false
            variable with regex matches                  | refs/heads/{v:\\d+}      | refs/heads/1           | true
            variable with regex rejects                   | refs/heads/{v:\\d+}      | refs/heads/x           | false
            brackets are literal, not a character class  | refs/heads/[a]           | refs/heads/a           | false
            double star inside a segment is a star pair  | refs/heads/a**b          | refs/heads/axxb        | true
            star never crosses segments at the root      | *                        | feature/x              | false
            """)
    void antPathSemantics(String pattern, String ref, boolean expectMatch) {
        assertThat(rule(pattern, ProtectedRef.MatchType.ANT).matches(ref))
                .as("pattern=%s ref=%s", pattern, ref)
                .isEqualTo(expectMatch);
    }

    @TableTest("""
            Scenario                    | pattern    | matchType | expectProblem
            blank is unfilled           | ""         | EXACT     | false
            spaced blank is unfilled    | "  "       | EXACT     | false
            plain pattern is fine       | main       | EXACT     | false
            leading space is rejected   | " main"    | EXACT     | true
            trailing space is rejected  | "main "    | PREFIX    | true
            invalid regex is rejected   | "v(\\d+"   | REGEX     | true
            valid regex is fine         | "v\\d+"    | REGEX     | false
            """)
    void patternProblem(String pattern, ProtectedRef.MatchType matchType, boolean expectProblem) {
        var problem = rule(pattern, matchType).patternProblem();
        assertThat(problem != null).isEqualTo(expectProblem);
    }

    @Test
    void validateRejectsTheFirstBadRule() {
        var bad = List.of(rule("main", ProtectedRef.MatchType.EXACT), rule(" main", ProtectedRef.MatchType.EXACT));
        assertThrows(IllegalArgumentException.class, () -> ProtectedRef.validate("refsInclude", bad));
        assertDoesNotThrow(() -> ProtectedRef.validate("refsInclude", null));
        assertDoesNotThrow(() -> ProtectedRef.validate("refsInclude", List.of()));
    }
}
