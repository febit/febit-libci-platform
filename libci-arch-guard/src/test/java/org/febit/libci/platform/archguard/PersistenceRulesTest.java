/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.archguard;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.Set;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.febit.libci.platform.archguard.LayerPredicates.DAO;
import static org.febit.libci.platform.archguard.LayerPredicates.JOOQ_DSL;
import static org.febit.libci.platform.archguard.LayerPredicates.REPOSITORY_AGGREGATE;
import static org.febit.libci.platform.archguard.LayerPredicates.SERVICE_LAYER;

@LibciArchitectureTest
class PersistenceRulesTest {

    private static final String TRANSACTIONAL = "org.springframework.transaction.annotation.Transactional";

    @ArchTest
    static final ArchRule transactional_methods_must_not_be_self_invoked =
            classes().should(notSelfInvokeTransactionalMethods())
                    .because("self-invocation does not go through the proxy, so @Transactional silently fails"
                            + " (reliability)")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule transactional_must_be_public =
            methods().that().areAnnotatedWith(TRANSACTIONAL)
                    .should().bePublic()
                    .because("the proxy intercepts public methods only; @Transactional on a non-public method silently"
                            + " never opens a transaction (reliability)")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule transactional_must_not_be_declared_on_a_class =
            noClasses().should().beAnnotatedWith(TRANSACTIONAL)
                    .because("a class-level @Transactional escapes the public-method and rollbackFor checks and defaults"
                            + " to rolling back RuntimeException only; declare it per public method (reliability)")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule transactional_must_specify_rollback_for =
            methods().that().areAnnotatedWith(TRANSACTIONAL)
                    .should(specifyRollbackFor())
                    .because("write methods carry @Transactional(rollbackFor = Exception.class); without rollbackFor only"
                            + " RuntimeException rolls back, not checked exceptions (spec-libci-arch \"repository layer\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule daos_must_not_declare_transactions =
            noClasses().that().resideInAPackage("..repository.dao..")
                    .or().haveSimpleNameEndingWith("Dao")
                    .should().beAnnotatedWith(TRANSACTIONAL)
                    .because("transaction boundaries live in Service/Repository; @Transactional on a DAO is silently"
                            + " bypassed by proxying or a missing commit (database \"JOOQ\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule transactional_must_not_be_used_in_api_or_model =
            noClasses().that().resideInAnyPackage("..api..", "..model..")
                    .should().dependOnClassesThat()
                    .haveFullyQualifiedName(TRANSACTIONAL)
                    .because("transaction boundaries live in service / repository; declaring transactions in endpoints"
                            + " and VOs lets the boundary drift (architecture \"layered architecture\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule platform_classes_must_not_call_raw_sql_apis =
            classes().should(noRawSqlUsage())
                    .because("persistence goes through the jOOQ DSL and DAOs; calling JdbcTemplate / JdbcClient / JPA /"
                            + " Hibernate bypasses the condition allowlist, while JPA annotations on generated POs and"
                            + " jOOQ traits are metadata rather than query entry points (database \"raw SQL\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule api_classes_must_not_call_daos =
            noClasses().that().resideInAPackage("..api..")
                    .should().dependOnClassesThat(DAO)
                    .because("DAOs are reached only by Repos; a direct API-to-DAO call bypasses transactions and VO"
                            + " assembly (architecture \"layered architecture\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule repos_and_services_must_not_use_jooq_dsl =
            noClasses().that(REPOSITORY_AGGREGATE).or(SERVICE_LAYER)
                    .should().dependOnClassesThat(JOOQ_DSL)
                    .because("conditions and queries sink into semantic DAO methods; Repo and Service hold no jOOQ DSL"
                            + " (spec-libci-arch \"dedicated prohibitions\")")
                    .allowEmptyShould(false);

    private static final Set<String> RAW_SQL_PACKAGES = Set.of(
            "org.springframework.jdbc.core.",
            "jakarta.persistence.",
            "javax.persistence.",
            "org.hibernate."
    );

    private static boolean isRawSqlTarget(JavaClass owner) {
        var packageName = owner.getPackageName() + ".";
        return RAW_SQL_PACKAGES.stream().anyMatch(packageName::startsWith);
    }

    private static ArchCondition<JavaClass> noRawSqlUsage() {
        return new ArchCondition<>("not call JDBC / JPA / Hibernate runtime APIs") {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                for (var call : item.getMethodCallsFromSelf()) {
                    if (isRawSqlTarget(call.getTarget().getOwner())) {
                        events.add(SimpleConditionEvent.violated(call, "raw SQL method call: " + call.getDescription()));
                    }
                }
                for (var access : item.getFieldAccessesFromSelf()) {
                    if (isRawSqlTarget(access.getTarget().getOwner())) {
                        events.add(SimpleConditionEvent.violated(access,
                                "raw SQL field access: " + access.getDescription()));
                    }
                }
                for (var call : item.getConstructorCallsFromSelf()) {
                    if (isRawSqlTarget(call.getTarget().getOwner())) {
                        events.add(SimpleConditionEvent.violated(call,
                                "raw SQL constructor call: " + call.getDescription()));
                    }
                }
            }
        };
    }

    private static ArchCondition<JavaClass> notSelfInvokeTransactionalMethods() {
        return new ArchCondition<>("non-transactional methods do not call transactional methods of the same class") {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                for (var method : item.getMethods()) {
                    if (isTransactional(method)) {
                        continue;
                    }
                    for (var call : method.getMethodCallsFromSelf()) {
                        var target = call.getTarget().resolveMember().orElse(null);
                        if (target != null && target.getOwner().equals(item) && isTransactional(target)) {
                            events.add(SimpleConditionEvent.violated(call,
                                    "self-invocation bypasses the transaction proxy: " + method.getName() + " -> "
                                            + target.getName() + " (" + item.getName() + ")"));
                        }
                    }
                }
            }
        };
    }

    private static boolean isTransactional(JavaMethod method) {
        return method.isAnnotatedWith(TRANSACTIONAL);
    }

    private static ArchCondition<JavaMethod> specifyRollbackFor() {
        return new ArchCondition<>("@Transactional declares rollbackFor explicitly") {
            @Override
            public void check(JavaMethod method, ConditionEvents events) {
                var rollbackFor = method.getAnnotationOfType(Transactional.class).rollbackFor();
                if (Arrays.stream(rollbackFor).noneMatch(Exception.class::equals)) {
                    events.add(SimpleConditionEvent.violated(method,
                            "@Transactional must declare rollbackFor = Exception.class: " + method.getOwner().getName()
                                    + "." + method.getName()));
                }
            }
        };
    }
}
