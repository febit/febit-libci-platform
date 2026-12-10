/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.git;

import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.common.domain.ci.ProtectedRef;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.febit.libci.platform.common.git.RefMatcher.classify;
import static org.febit.libci.platform.common.git.RefMatcher.matchesAnyRule;
import static org.febit.libci.platform.common.git.RefMatcher.matchesRef;

class RefMatcherTest {

    private static ProtectedRef rule(String pattern, ProtectedRef.MatchType type) {
        var rule = new ProtectedRef();
        rule.setPattern(pattern);
        rule.setMatchType(type);
        return rule;
    }

    private static List<ProtectedRef> parseRules(List<String> specs) {
        if (specs == null) {
            return null;
        }
        var rules = new ArrayList<ProtectedRef>(specs.size());
        for (var spec : specs) {
            var sep = spec.indexOf('=');
            if (sep < 0) {
                throw new IllegalArgumentException("rule must be TYPE=pattern -> " + spec);
            }
            var pattern = spec.substring(sep + 1).trim();
            rules.add(rule(pattern.isEmpty() ? null : pattern,
                    ProtectedRef.MatchType.valueOf(spec.substring(0, sep).trim())));
        }
        return rules;
    }

    @TableTest("""
            Scenario                                      | pattern       | matchType | ref             | expectMatch
            EXACT requires full equality                  | main          | EXACT     | main            | true
            EXACT rejects trailing slash                  | main          | EXACT     | main/           | false
            EXACT rejects prefix                          | main          | EXACT     | refs/heads/main | false
            PREFIX ignores segment boundary               | feature       | PREFIX    | feature/x       | true
            PREFIX is a literal prefix, not segment-aware | feature       | PREFIX    | features/x      | true
            REGEX matches whole ref                       | main          | REGEX     | main            | true
            // full match, not find: covering a prefix requires .*/main
            REGEX rejects prefix                          | main          | REGEX     | refs/heads/main | false
            REGEX with .* covers prefix                   | .*/main       | REGEX     | refs/heads/main | true
            ANT without wildcard requires full equality   | main          | ANT       | main            | true
            ANT without wildcard rejects prefix           | main          | ANT       | refs/heads/main | false
            ANT single star stays within one segment      | release/*     | ANT       | release/1.0     | true
            ANT single star does not cross segments       | release/*     | ANT       | release/1.0/x   | false
            // AntPathMatcher: ** matches zero segments; repeated ** must match too (naive impl never matches -> regression guard)
            ANT ** matches zero segments                  | release/**    | ANT       | release         | true
            ANT **/x matches one segment                  | **/hotfix     | ANT       | hotfix          | true
            ANT repeated ** also match                    | **/release/** | ANT       | refs/release/1  | true
            """)
    void singleRuleSemantics(String pattern, ProtectedRef.MatchType matchType, String ref, boolean expectMatch) {
        assertThat(matchesRef(List.of(rule(pattern, matchType)), null, ref))
                .as("pattern=%s type=%s ref=%s", pattern, matchType, ref)
                .isEqualTo(expectMatch);
    }

    @TableTest("""
            Scenario                                           | includes                      | excludes             | ref             | expectMatch
            no rules configured                                |                               |                      | main            | true
            no rules configured, any ref                       |                               |                      | refs/heads/main | true
            empty lists behave like no rules                   | []                            | []                   | anything        | true
            include rules are OR (first rule hits)             | [EXACT=main, PREFIX=feature/] |                      | main            | true
            include rules are OR (second rule hits)            | [EXACT=main, PREFIX=feature/] |                      | feature/x       | true
            no include rule hits                               | [EXACT=main, PREFIX=release/] |                      | dev             | false
            unfilled include row is not a rule                 | [ANT=]                        |                      | main            | true
            unfilled include row does not shadow others        | [EXACT=, EXACT=main]          |                      | main            | true
            unfilled include row does not shadow others (miss) | [EXACT=, EXACT=main]          |                      | dev             | false
            exclude vetoes an included ref                     | [PREFIX=release/]             | [PREFIX=release/tmp] | release/tmp/x   | false
            exclude vetoes an included ref (other branch)      | [PREFIX=release/]             | [PREFIX=release/tmp] | release/1.0     | true
            exclude applies when includes are empty            |                               | [PREFIX=feature/]    | feature/x       | false
            exclude applies when includes are empty (other)    |                               | [PREFIX=feature/]    | main            | true
            empty exclude list does not filter                 | [EXACT=main]                  | []                   | main            | true
            unfilled exclude row does not veto                 | [EXACT=main]                  | [ANT=]               | main            | true
            """)
    void listSemantics(List<String> includes, List<String> excludes, String ref, boolean expectMatch) {
        assertThat(matchesRef(parseRules(includes), parseRules(excludes), ref))
                .as("includes=%s excludes=%s ref=%s", includes, excludes, ref)
                .isEqualTo(expectMatch);
    }

    @TableTest("""
            Scenario                     | rules                         | ref         | expectMatch
            no rules configured          |                               | main        | false
            empty rule list              | []                            | main        | false
            only an unfilled row         | [ANT=]                        | main        | false
            any rule hits (exact)        | [EXACT=main, PREFIX=release/] | main        | true
            any rule hits (prefix)       | [EXACT=main, PREFIX=release/] | release/1.0 | true
            no rule hits                 | [EXACT=main, PREFIX=release/] | dev         | false
            """)
    void anyRuleSemantics(List<String> rules, String ref, boolean expectMatch) {
        assertThat(matchesAnyRule(parseRules(rules), ref))
                .as("rules=%s ref=%s", rules, ref)
                .isEqualTo(expectMatch);
    }

    @TableTest("""
            Scenario                            | includes      | excludes        | ref      | expect
            no includes configured is include   |               |                 | main     | INCLUDE
            empty includes is include           | []            |                 | main     | INCLUDE
            unfilled row is not a rule          | [ANT=]        |                 | main     | INCLUDE
            include hit is include              | [EXACT=main]  |                 | main     | INCLUDE
            include miss is none                | [EXACT=main]  |                 | dev      | NONE
            exclude hit wins over include       | [PREFIX=rel/] | [EXACT=rel/tmp] | rel/tmp  | EXCLUDE
            exclude hit without includes        |               | [PREFIX=rel/]   | rel/x    | EXCLUDE
            exclude miss keeps include          | [PREFIX=rel/] | [EXACT=rel/tmp] | rel/1.0  | INCLUDE
            """)
    void classifySemantics(List<String> includes, List<String> excludes, String ref, RefMatcher.Classification expect) {
        assertThat(classify(parseRules(includes), parseRules(excludes), ref))
                .as("includes=%s excludes=%s ref=%s", includes, excludes, ref)
                .isEqualTo(expect);
    }

    @Test
    void matchesRefIsIncludeClassification() {
        var includeSets = new List<?>[]{null, List.of(), List.of("ANT="), List.of("EXACT=main", "PREFIX=feature/")};
        var excludeSets = new List<?>[]{null, List.of(), List.of("ANT="), List.of("PREFIX=feature/tmp")};
        var refs = new String[]{"main", "feature/x", "feature/tmp/y", "dev"};

        for (var includes : includeSets) {
            for (var excludes : excludeSets) {
                for (var ref : refs) {
                    @SuppressWarnings("unchecked")
                    var in = parseRules((List<String>) includes);
                    @SuppressWarnings("unchecked")
                    var ex = parseRules((List<String>) excludes);
                    assertThat(matchesRef(in, ex, ref))
                            .as("includes=%s excludes=%s ref=%s", includes, excludes, ref)
                            .isEqualTo(classify(in, ex, ref) == RefMatcher.Classification.INCLUDE);
                }
            }
        }
    }
}
