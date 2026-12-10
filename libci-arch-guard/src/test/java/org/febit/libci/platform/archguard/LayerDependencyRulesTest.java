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
import com.tngtech.archunit.lang.ArchRule;

import java.util.Set;
import java.util.stream.Collectors;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.febit.libci.platform.archguard.Architecture.inLayers;
import static org.febit.libci.platform.archguard.LayerPredicates.ASSEMBLER_LAYER;
import static org.febit.libci.platform.archguard.LayerPredicates.DAO;
import static org.febit.libci.platform.archguard.LayerPredicates.ORCHESTRATION_LAYERS;
import static org.febit.libci.platform.archguard.LayerPredicates.REPOSITORY_AGGREGATE;
import static org.febit.libci.platform.archguard.LayerPredicates.SERVICE_LAYER;
import static org.febit.libci.platform.archguard.LayerPredicates.UPPER_LAYERS;
import static org.junit.jupiter.api.Assertions.assertTrue;

@LibciArchitectureTest
class LayerDependencyRulesTest {

    @ArchTest
    static final ArchRule services_must_not_depend_on_api =
            noClasses().that(SERVICE_LAYER)
                    .should().dependOnClassesThat(inLayers("api"))
                    .because("the orchestration layer sits below endpoints; depending back on them creates a cycle"
                            + " (architecture \"dependency direction\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule daos_must_not_depend_on_upper_layers =
            noClasses().that(DAO)
                    .should().dependOnClassesThat(inLayers("api", "service", "component", "assembler"))
                    .because("DAOs expose only POs and query conditions; reaching into api / service / component /"
                            + " assembler inverts the layer direction (architecture \"layer responsibilities\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule models_must_not_depend_on_repos =
            noClasses().that().resideInAPackage("..model..")
                    .should().dependOnClassesThat(
                            inLayers("repository").and(DescribedPredicate.not(inLayers("dao"))))
                    .because("VO/Form/Filter carry conditions only: no Repos, while DAO condition helpers such as"
                            + " Sql.hasProjectAccess are the allowed exception (architecture \"dependency direction\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule infrastructure_layers_must_not_call_api =
            noClasses().that().resideInAnyPackage(
                            "..store..",
                            "..listeners..",
                            "..guard..",
                            "..lifecycle..",
                            "..cleanup..",
                            "..component.."
                    )
                    .should().dependOnClassesThat(inLayers("api"))
                    .because("state stores and event handlers sit above endpoints; depending back on them creates a"
                            + " cycle (architecture \"dependency direction\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule auth_facades_must_not_call_upper_layers =
            noClasses().that().resideInAPackage("..auth..")
                    .should().dependOnClassesThat(UPPER_LAYERS)
                    .because("the auth facade sits above endpoints; depending back on them drags permission checks into"
                            + " orchestration (architecture \"dependency direction\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule assemblers_must_not_call_upper_layers =
            noClasses().that(ASSEMBLER_LAYER)
                    .should().dependOnClassesThat(ORCHESTRATION_LAYERS)
                    .because("assembly reads Repo/DAO only and never flows back into api / service / lifecycle / planner"
                            + " or component beans (spec-libci-arch \"reference assembly\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule assemblers_must_not_depend_on_repos =
            noClasses().that(ASSEMBLER_LAYER)
                    .should().dependOnClassesThat(REPOSITORY_AGGREGATE)
                    .because("an Assembler reads POs/refs from the API side; injecting a Repo makes reference assembly"
                            + " own persistence and closes the injection cycle (spec-libci-arch \"reference assembly\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule models_must_not_call_upper_layers =
            noClasses().that().resideInAPackage("..model..")
                    .should().dependOnClassesThat(UPPER_LAYERS)
                    .because("VO/Form/Filter are endpoint contracts and never flow back into orchestration"
                            + " (architecture \"dependency direction\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule repositories_must_not_call_orchestration =
            noClasses().that(REPOSITORY_AGGREGATE)
                    .should().dependOnClassesThat(ORCHESTRATION_LAYERS)
                    .because("a Repo owns one aggregate and its own write path; reaching into api / service / lifecycle"
                            + " / planner or a non-infrastructure *Service inverts the dependency and breaks"
                            + " aggregation boundaries (architecture \"dependency direction\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule repositories_must_not_call_assemblers =
            noClasses().that(REPOSITORY_AGGREGATE)
                    .should().dependOnClassesThat(ASSEMBLER_LAYER)
                    .because("a Repo produces its own aggregate data; VO assembly belongs to Assemblers above it"
                            + " (spec-libci-arch \"reference assembly\")")
                    .allowEmptyShould(false);

    private static final String WORKFLOW_LIFECYCLE_PACKAGE =
            "org.febit.libci.platform.workflow.lifecycle";
    private static final Set<String> ALLOWED_WORKFLOW_LIFECYCLE_ENDPOINTS = Set.of(
            "org.febit.libci.platform.workflow.api.JobApi",
            "org.febit.libci.platform.workflow.api.PipelineApi"
    );

    private static final DescribedPredicate<JavaClass> WORKFLOW_LIFECYCLE =
            new DescribedPredicate<>("workflow lifecycle") {
                @Override
                public boolean test(JavaClass javaClass) {
                    return javaClass.getName().startsWith(WORKFLOW_LIFECYCLE_PACKAGE + ".");
                }
            };

    private static final DescribedPredicate<JavaClass> ALLOWED_WORKFLOW_LIFECYCLE_API =
            new DescribedPredicate<>("allowlisted workflow lifecycle endpoints") {
                @Override
                public boolean test(JavaClass javaClass) {
                    return ALLOWED_WORKFLOW_LIFECYCLE_ENDPOINTS.contains(javaClass.getName());
                }
            };

    @ArchTest
    static final ArchRule only_allowlisted_endpoints_may_call_workflow_lifecycle =
            noClasses().that(Architecture.ENDPOINT)
                    .and(DescribedPredicate.not(ALLOWED_WORKFLOW_LIFECYCLE_API))
                    .should().dependOnClassesThat(WORKFLOW_LIFECYCLE)
                    .because("workflow internal contract endpoints eat external contracts and translate responses,"
                            + " so they are Biz and may drive domain lifecycle; the allowlist keeps that exception"
                            + " from spreading (spec-libci-arch \"Biz vs Service\")")
                    .allowEmptyShould(false);

    @ArchTest
    static void sentinel_workflow_lifecycle_allowlist_is_exercised(JavaClasses classes) {
        var exercised = classes.stream()
                .filter(ALLOWED_WORKFLOW_LIFECYCLE_API)
                .filter(javaClass -> javaClass.getDirectDependenciesFromSelf().stream()
                        .anyMatch(dependency -> WORKFLOW_LIFECYCLE.test(dependency.getTargetClass())))
                .map(JavaClass::getName)
                .collect(Collectors.toSet());
        assertTrue(exercised.containsAll(ALLOWED_WORKFLOW_LIFECYCLE_ENDPOINTS),
                "workflow lifecycle allowlist has stale entries: " + ALLOWED_WORKFLOW_LIFECYCLE_ENDPOINTS);
    }
}
