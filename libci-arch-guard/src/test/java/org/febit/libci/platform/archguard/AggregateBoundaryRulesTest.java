/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.archguard;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;

import org.febit.libci.platform.console.avatar.AvatarService;

import java.util.Set;

import static com.tngtech.archunit.core.domain.JavaClass.Predicates.simpleNameEndingWith;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.febit.libci.platform.archguard.LayerPredicates.DAO;
import static org.febit.libci.platform.archguard.LayerPredicates.REPOSITORY_AGGREGATE;
import static org.febit.libci.platform.archguard.LayerPredicates.SERVICE_LAYER;

@LibciArchitectureTest
class AggregateBoundaryRulesTest {

    private static final String PROJECT_MEMBER_DAO =
            "org.febit.libci.platform.console.repository.dao.ProjectMemberDao";
    private static final String ACCOUNT_LIVENESS_DAO =
            "org.febit.libci.platform.console.repository.dao.AccountLivenessDao";
    private static final Set<String> PROJECT_MEMBER_DAO_OWNERS = Set.of(
            "org.febit.libci.platform.console.repository.ProjectMemberRepo");
    private static final Set<String> ACCOUNT_LIVENESS_DAO_OWNERS = Set.of(
            "org.febit.libci.platform.console.repository.AccountRepo",
            "org.febit.libci.platform.console.repository.AccountPermissionRepo");
    private static final String TRANSACTIONAL = "org.springframework.transaction.annotation.Transactional";

    private static final DescribedPredicate<JavaClass> PROTOCOL_VO =
            new DescribedPredicate<>("protocol VO under ..model..") {
                @Override
                public boolean test(JavaClass javaClass) {
                    return javaClass.getPackageName().contains(".model.") && javaClass.getSimpleName().endsWith("VO");
                }
            };

    @ArchTest
    static final ArchRule repositories_must_not_depend_on_other_repos =
            noClasses().that(REPOSITORY_AGGREGATE)
                    .should().dependOnClassesThat(REPOSITORY_AGGREGATE)
                    .because("a Repo owns one aggregate; injecting another Repo escapes the aggregate boundary,"
                            + " move the read to service or a reference Assembler"
                            + " (spec-libci-arch \"aggregate boundaries\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule only_project_member_repo_may_depend_on_project_member_dao =
            noClasses().that(REPOSITORY_AGGREGATE)
                    .and(DescribedPredicate.not(byFullName(PROJECT_MEMBER_DAO_OWNERS)))
                    .should().dependOnClassesThat().haveFullyQualifiedName(PROJECT_MEMBER_DAO)
                    .because("project members are their own aggregate; cross-aggregate writes go through"
                            + " ProjectService -> ProjectMemberRepo (spec-libci-arch \"Repository layer\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule only_account_repos_may_depend_on_account_liveness_dao =
            noClasses().that(REPOSITORY_AGGREGATE)
                    .and(DescribedPredicate.not(byFullName(ACCOUNT_LIVENESS_DAO_OWNERS)))
                    .should().dependOnClassesThat().haveFullyQualifiedName(ACCOUNT_LIVENESS_DAO)
                    .because("account liveness belongs to the account aggregate; project deletion must not bump it"
                            + " (spec-libci-arch \"Repository layer\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule only_avatar_service_may_call_dao =
            noClasses().that(SERVICE_LAYER)
                    .and().areNotAssignableTo(AvatarService.class)
                    .should().dependOnClassesThat(DAO)
                    .because("command paths persist through the Repo; AvatarService owns avatar column access and"
                            + " that exception must not spread (architecture \"layer responsibilities\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule services_must_not_depend_on_biz =
            noClasses().that(SERVICE_LAYER)
                    .should().dependOnClassesThat(simpleNameEndingWith("Biz"))
                    .because("call direction is one-way: Biz -> Service. A Service injecting Biz makes the domain"
                            + " lifecycle depend on its own orchestration (spec-libci-arch \"Biz vs Service\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule biz_methods_must_not_be_transactional =
            classes().that(simpleNameEndingWith("Biz"))
                    .should(notDeclareTransactionalMethods())
                    .because("Biz orchestrates domain lifecycle and leaves transaction semantics to the domain;"
                            + " a @Transactional there hides the boundary (spec-libci-arch \"Biz vs Service\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule repositories_must_not_return_protocol_vos =
            classes().that(REPOSITORY_AGGREGATE)
                    .should(notReturnViewObjects())
                    .because("a VO under ..model.. is the API protocol layer; a Repo returns POs or domain results"
                            + " (e.g. GitWebhookToken under common.domain), and the Assembler builds the protocol VO"
                            + " (spec-libci-arch \"dedicated prohibitions\")")
                    .allowEmptyShould(false);

    private static ArchCondition<JavaClass> notReturnViewObjects() {
        return new ArchCondition<>("not return a VO from a public method") {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                for (var method : item.getMethods()) {
                    if (!method.getModifiers().contains(JavaModifier.PUBLIC)) {
                        continue;
                    }
                    if (RuleSupport.mentionsType(method.getReturnType(), PROTOCOL_VO)) {
                        events.add(SimpleConditionEvent.violated(method,
                                "Repo method returns a protocol VO: " + item.getName() + "." + method.getName()
                                        + " -> " + method.getRawReturnType().getName()));
                    }
                }
            }
        };
    }

    private static DescribedPredicate<JavaClass> byFullName(Set<String> names) {
        return new DescribedPredicate<>("classes with full names " + names) {
            @Override
            public boolean test(JavaClass javaClass) {
                return names.contains(javaClass.getName());
            }
        };
    }

    private static ArchCondition<JavaClass> notDeclareTransactionalMethods() {
        return new ArchCondition<>("declare no @Transactional methods") {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                for (var method : item.getMethods()) {
                    if (method.isAnnotatedWith(TRANSACTIONAL)) {
                        events.add(SimpleConditionEvent.violated(method,
                                "Biz method carries @Transactional: " + item.getName() + "." + method.getName()));
                    }
                }
            }
        };
    }
}
