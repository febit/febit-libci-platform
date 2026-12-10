/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.archguard;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;

import java.util.stream.Collectors;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static org.febit.libci.platform.archguard.PermissionRulesSupport.CONDITIONAL_ON_PROPERTY;
import static org.febit.libci.platform.archguard.PermissionRulesSupport.FAKE_AUTH_PROPERTY;
import static org.febit.libci.platform.archguard.PermissionRulesSupport.PROFILE;
import static org.febit.libci.platform.archguard.PermissionRulesSupport.STANDARD_AUTH_RESOLVERS;
import static org.febit.libci.platform.archguard.PermissionRulesSupport.WEB_REQUEST_APP_AUTH_RESOLVER_IMPL;
import static org.febit.libci.platform.archguard.PermissionRulesSupport.containsFakeProperty;
import static org.febit.libci.platform.archguard.PermissionRulesSupport.containsLocalProfile;
import static org.junit.jupiter.api.Assertions.assertTrue;

@LibciArchitectureTest
class AuthResolverRulesTest {

    @ArchTest
    static final ArchRule non_standard_auth_resolvers_must_be_profile_gated =
            classes().that(WEB_REQUEST_APP_AUTH_RESOLVER_IMPL)
                    .should(beProfileGatedUnlessStandard())
                    .because("a WebRequestAppAuthResolver that is not a standard credential-verifying resolver must"
                            + " declare a non-empty @Profile, so it cannot be active in all profiles / production by"
                            + " accident (auth backdoor)")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule fake_auth_resolver_must_be_local_only =
            classes().that(WEB_REQUEST_APP_AUTH_RESOLVER_IMPL)
                    .and(new DescribedPredicate<>("named Fake") {
                        @Override
                        public boolean test(JavaClass javaClass) {
                            return javaClass.getSimpleName().contains("Fake");
                        }
                    })
                    .should(beLocalOnlyFake())
                    .because("FakeWebRequestAppAuthResolver logs in any user by username without verifying credentials;"
                            + " it must be @Profile(\"local\") and opt-in via @ConditionalOnProperty("
                            + FAKE_AUTH_PROPERTY
                            + "=true, matchIfMissing=false) so it can never activate in production (auth backdoor)")
                    .allowEmptyShould(false);

    @ArchTest
    static void sentinel_standard_auth_resolvers_are_recognized(JavaClasses classes) {
        var found = classes.stream()
                .map(JavaClass::getName)
                .filter(STANDARD_AUTH_RESOLVERS::contains)
                .collect(Collectors.toSet());
        assertTrue(found.containsAll(STANDARD_AUTH_RESOLVERS),
                "standard auth resolver allowlist has stale entries: " + STANDARD_AUTH_RESOLVERS);
    }

    @ArchTest
    static void sentinel_fake_auth_resolver_is_recognized(JavaClasses classes) {
        var found = classes.stream()
                .filter(WEB_REQUEST_APP_AUTH_RESOLVER_IMPL)
                .anyMatch(javaClass -> javaClass.getSimpleName().contains("Fake"));
        assertTrue(found, "FakeWebRequestAppAuthResolver not recognized; check its class name / interface");
    }

    private static ArchCondition<JavaClass> beProfileGatedUnlessStandard() {
        return new ArchCondition<>("be @Profile-gated unless a standard verifier") {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                if (STANDARD_AUTH_RESOLVERS.contains(item.getName())) {
                    return;
                }
                if (!item.isAnnotatedWith(PROFILE)) {
                    events.add(SimpleConditionEvent.violated(item,
                            "non-standard WebRequestAppAuthResolver must be @Profile-gated: " + item.getName()));
                    return;
                }
                var value = item.getAnnotationOfType(PROFILE).get("value").orElse(null);
                if (RuleSupport.stringValues(value).isEmpty()) {
                    events.add(SimpleConditionEvent.violated(item,
                            "non-standard WebRequestAppAuthResolver has an empty @Profile: " + item.getName()));
                }
            }
        };
    }

    private static ArchCondition<JavaClass> beLocalOnlyFake() {
        return new ArchCondition<>("be @Profile(\"local\") and opt-in only") {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                if (!item.isAnnotatedWith(PROFILE)) {
                    events.add(SimpleConditionEvent.violated(item,
                            "Fake resolver must be @Profile: " + item.getName()));
                } else if (!containsLocalProfile(item.getAnnotationOfType(PROFILE).get("value").orElse(null))) {
                    events.add(SimpleConditionEvent.violated(item,
                            "Fake resolver must be @Profile(\"local\"): " + item.getName()));
                }
                if (!item.isAnnotatedWith(CONDITIONAL_ON_PROPERTY)) {
                    events.add(SimpleConditionEvent.violated(item,
                            "Fake resolver must be @ConditionalOnProperty(" + FAKE_AUTH_PROPERTY + "): "
                                    + item.getName()));
                } else {
                    var ann = item.getAnnotationOfType(CONDITIONAL_ON_PROPERTY);
                    var name = ann.get("name").orElse(null);
                    var havingValue = ann.get("havingValue").orElse(null);
                    var matchIfMissing = ann.get("matchIfMissing").orElse(false);
                    if (!containsFakeProperty(name) || !"true".equals(havingValue)
                            || !Boolean.FALSE.equals(matchIfMissing)) {
                        events.add(SimpleConditionEvent.violated(item,
                                "Fake resolver must be @ConditionalOnProperty(name=" + FAKE_AUTH_PROPERTY
                                        + ", havingValue=\"true\", matchIfMissing=false): " + item.getName()));
                    }
                }
            }
        };
    }
}
