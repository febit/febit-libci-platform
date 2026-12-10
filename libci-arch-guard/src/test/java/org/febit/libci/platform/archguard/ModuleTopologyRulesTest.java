/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.archguard;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;

import java.util.Arrays;
import java.util.Optional;
import java.util.stream.Collectors;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static org.junit.jupiter.api.Assertions.assertTrue;

@LibciArchitectureTest
class ModuleTopologyRulesTest {

    @ArchTest
    static final ArchRule platform_classes_must_belong_to_a_registered_module =
            classes().that().resideInAPackage(PlatformModule.BASE_PACKAGE + "..")
                    .should(belongToRegisteredModule())
                    .because("a new package root or module must be registered in PlatformModule, otherwise the DAG table"
                            + " silently drifts (spec-libci-arch \"backend module split\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule modules_must_follow_the_dependency_dag =
            classes().that().resideInAPackage(PlatformModule.BASE_PACKAGE + "..")
                    .should(followModuleDag())
                    .because("module dependencies form a DAG; any edge against the table is either a reverse"
                            + " dependency or part of a cycle, and both prevent splitting and deploying the app on demand"
                            + " (spec-libci-arch \"backend module split\")")
                    .allowEmptyShould(false);

    @ArchTest
    static void sentinel_every_module_is_on_the_test_classpath(JavaClasses classes) {
        var covered = classes.stream()
                .map(JavaClass::getName)
                .map(PlatformModule::resolve)
                .flatMap(Optional::stream)
                .collect(Collectors.toSet());
        var missing = Arrays.stream(PlatformModule.values())
                .filter(module -> !covered.contains(module))
                .toList();
        assertTrue(missing.isEmpty(), "main artifacts of these modules are not on the test classpath: " + missing);
    }

    private static ArchCondition<JavaClass> belongToRegisteredModule() {
        return new ArchCondition<>("belong to a registered module") {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                if (PlatformModule.BASE_PACKAGE.equals(item.getPackageName())) {
                    return;
                }
                if (PlatformModule.resolve(item.getName()).isEmpty()) {
                    events.add(SimpleConditionEvent.violated(item,
                            "not registered in PlatformModule: " + item.getName()));
                }
            }
        };
    }

    private static ArchCondition<JavaClass> followModuleDag() {
        return new ArchCondition<>("depend only on modules the DAG allows") {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                var origin = PlatformModule.resolve(item.getName()).orElse(null);
                if (origin == null) {
                    return;
                }
                for (var dependency : item.getDirectDependenciesFromSelf()) {
                    var target = PlatformModule.resolve(dependency.getTargetClass().getName()).orElse(null);
                    if (target == null || origin.allows(target)) {
                        continue;
                    }
                    events.add(SimpleConditionEvent.violated(dependency,
                            origin + " must not depend on " + target + ": " + dependency.getDescription()));
                }
            }
        };
    }
}
