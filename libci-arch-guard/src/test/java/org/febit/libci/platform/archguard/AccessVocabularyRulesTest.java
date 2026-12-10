/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.archguard;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static org.febit.libci.platform.archguard.PermissionRulesSupport.implementsAccess;
import static org.junit.jupiter.api.Assertions.assertFalse;

@LibciArchitectureTest
class AccessVocabularyRulesTest {

    @ArchTest
    static final ArchRule access_points_must_reside_in_common_domain_access =
            classes().that(implementsAccess())
                    .should().resideInAPackage("..common.domain.access..")
                    .because("resource access points are the single permission vocabulary; defining them elsewhere"
                            + " lets callers invent codes that no Authing can resolve (permissions \"access points\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule access_points_must_be_enums =
            classes().that(implementsAccess())
                    .should().beEnums()
                    .because("an access point is a closed vocabulary; a class would let callers construct arbitrary"
                            + " values that no Authing can resolve (permissions \"access points\")")
                    .allowEmptyShould(false);

    @ArchTest
    static void sentinel_access_points_are_recognized(JavaClasses classes) {
        var found = classes.stream()
                .filter(implementsAccess())
                .map(javaClass -> javaClass.getPackageName() + "." + javaClass.getSimpleName())
                .toList();
        assertFalse(found.isEmpty(), "no Access implementation recognized; check the interface FQN");
        assertFalse(found.stream().anyMatch(name -> !name.startsWith("org.febit.libci.platform.common.domain.access.")),
                "Access implementations outside common.domain.access: " + found);
    }
}
