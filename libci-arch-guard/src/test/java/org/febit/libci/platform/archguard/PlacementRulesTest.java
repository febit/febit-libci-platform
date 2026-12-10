/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.archguard;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

@LibciArchitectureTest
class PlacementRulesTest {

    @ArchTest
    static final ArchRule web_endpoints_must_reside_in_api_packages =
            classes().that(Architecture.ENDPOINT)
                    .should().resideInAPackage("..api..")
                    .because("HTTP endpoints live in api packages, sharing a layer with permission annotations and"
                            + " protocol shapes (architecture \"layer responsibilities\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule models_and_domain_types_must_not_be_beans =
            noClasses().that().resideInAnyPackage("..model..", "..domain..")
                    .should().dependOnClassesThat().resideInAPackage("org.springframework.stereotype..")
                    .because("VOs and domain objects are built by callers; registering them as beans drags container"
                            + " lifecycle into pure models (architecture \"layer responsibilities\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule repositories_must_reside_in_repository_packages =
            classes().that().areAnnotatedWith(Architecture.REPOSITORY)
                    .should().resideInAPackage("..repository..")
                    .because("Repos/DAOs live in repository packages; scattering them across business packages breaks"
                            + " layering and per-layer lookup (architecture \"layer responsibilities\")")
                    .allowEmptyShould(false);

    private static final DescribedPredicate<JavaClass> TOP_LEVEL_CLASS =
            new DescribedPredicate<>("top-level classes") {
                @Override
                public boolean test(JavaClass javaClass) {
                    return !javaClass.getName().contains("$")
                            && !"package-info".equals(javaClass.getSimpleName());
                }
            };

    @ArchTest
    static final ArchRule repositories_must_carry_repository_annotation =
            classes().that().resideInAPackage("..repository..")
                    .and().resideOutsideOfPackage("..repository.dao..")
                    .and(TOP_LEVEL_CLASS)
                    .should().beAnnotatedWith(Architecture.REPOSITORY)
                    .because("every Repo is a Spring bean; a missing annotation silently skips wiring"
                            + " (architecture \"layer responsibilities\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule reference_aware_types_must_reside_in_model_aware =
            classes().that().haveSimpleNameEndingWith("Aware")
                    .should().resideInAPackage("..model.aware..")
                    .because("aware interfaces are reference-assembly contracts; scattering them breaks the"
                            + " reference triad's package boundary (spec-libci-arch \"reference assembly\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule lite_vo_types_must_reside_in_model_lite =
            classes().that().haveSimpleNameEndingWith("LiteVO")
                    .should().resideInAPackage("..model.lite..")
                    .because("lite VOs are the list-view half of a VO; keeping them beside full VOs hides which"
                            + " factory belongs to which aggregate (spec-libci-arch \"reference assembly\")")
                    .allowEmptyShould(false);
}
