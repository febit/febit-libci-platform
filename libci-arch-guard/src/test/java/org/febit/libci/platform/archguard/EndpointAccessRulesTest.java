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

import org.febit.libci.platform.common.auth.PermissionCodes;

import java.util.stream.Collectors;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.febit.libci.platform.archguard.PermissionRulesSupport.ADMIN_PERMISSION;
import static org.febit.libci.platform.archguard.PermissionRulesSupport.ADMIN_SCOPE_PERMISSIONS;
import static org.febit.libci.platform.archguard.PermissionRulesSupport.ANONYMOUS_API;
import static org.febit.libci.platform.archguard.PermissionRulesSupport.MACHINE_PERMISSION_CODES;
import static org.febit.libci.platform.archguard.PermissionRulesSupport.declaresAccess;
import static org.febit.libci.platform.archguard.PermissionRulesSupport.mentionsAdminVo;
import static org.febit.libci.platform.archguard.PermissionRulesSupport.outsideAdminScope;
import static org.febit.libci.platform.archguard.PermissionRulesSupport.permissionCodesOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@LibciArchitectureTest
class EndpointAccessRulesTest {

    @ArchTest
    static final ArchRule endpoint_methods_must_declare_access =
            classes().that(Architecture.ENDPOINT)
                    .should(declareAccess())
                    .because("every endpoint declares admission explicitly via @Permissions.* or @AnonymousApi; a missing"
                                    + " annotation is resolved as FORBIDDEN_ABSENT and rejected at runtime"
                                    + " (permissions \"decisions\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule adminvo_returning_endpoints_must_be_admin_gated =
            classes().that(Architecture.ENDPOINT)
                    .should(adminVoReturnsAreAdminGated())
                    .because("AdminVO exposes privileged administration data, so only ..api.admin.. endpoints may return"
                                    + " it, and those methods must carry @Permissions.Admin or @Permissions.Maintenance"
                                    + " (permissions \"decisions\"; spec-libci-arch \"endpoint shapes\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule basicuser_endpoints_must_not_mix_machine_codes =
            classes().that(Architecture.ENDPOINT)
                    .should(notMixBasicUserWithMachineCodes())
                    .because("an account subject hits the BASIC_USER short-circuit in PermissionVerifierImpl.isAllow,"
                            + " so mixing @Permissions.BasicUser with a machine code lets accounts bypass the"
                            + " machine-code requirement (permissions \"decisions\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule admin_permissions_must_reside_in_admin_package =
            noClasses().that().resideOutsideOfPackage("..api.admin..")
                    .should().dependOnClassesThat().haveFullyQualifiedName(ADMIN_PERMISSION)
                    .because("super-admin endpoints are a separate permission domain; @Permissions.Admin stays in"
                            + " api.admin so it can be reviewed apart from the BasicUser domain"
                            + " (permissions \"decisions\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule admin_package_endpoints_must_use_admin_or_maintenance_only =
            noClasses().that().resideInAPackage("..api.admin..")
                    .should().dependOnClassesThat(outsideAdminScope())
                    .because("super-admin endpoints allow only @Permissions.Admin / Maintenance; @AnonymousApi,"
                            + " basic-user or machine-identity gates break permission review (permissions \"decisions\")")
                    .allowEmptyShould(false);

    @ArchTest
    static void sentinel_basicuser_and_machine_codes_are_recognized(JavaClasses classes) {
        var codes = classes.stream()
                .flatMap(javaClass -> javaClass.getMethods().stream())
                .filter(Architecture::isEndpointMethod)
                .flatMap(method -> permissionCodesOf(method).stream())
                .collect(Collectors.toSet());
        assertTrue(codes.contains("BasicUser"),
                "@Permissions.BasicUser not recognized on any endpoint method, check the annotation FQN");
        assertTrue(codes.stream().anyMatch(MACHINE_PERMISSION_CODES::contains),
                "no machine-code @Permissions recognized on any endpoint method, check the annotation FQN: "
                        + MACHINE_PERMISSION_CODES);
        assertEquals(PermissionCodes.WORKLOAD_CODES.size(), MACHINE_PERMISSION_CODES.size(),
                "workload codes in PermissionCodes are not all declared as @Permissions annotations: "
                        + PermissionCodes.WORKLOAD_CODES);
    }

    @ArchTest
    static void sentinel_adminvo_returning_endpoints_are_recognized(JavaClasses classes) {
        var recognized = classes.stream()
                .flatMap(javaClass -> javaClass.getMethods().stream())
                .filter(Architecture::isEndpointMethod)
                .filter(method -> mentionsAdminVo(method.getReturnType()))
                .map(method -> method.getOwner().getName() + "." + method.getName())
                .collect(Collectors.toSet());
        assertTrue(!recognized.isEmpty(),
                "no endpoint method returning AdminVO recognized; check mentionsAdminVo and the AdminVO naming suffix");
    }

    @ArchTest
    static void sentinel_admin_scope_permissions_are_recognized(JavaClasses classes) {
        var used = classes.stream()
                .flatMap(javaClass -> javaClass.getDirectDependenciesFromSelf().stream())
                .map(dependency -> dependency.getTargetClass().getName())
                .filter(name -> name.startsWith(Architecture.PERMISSIONS))
                .collect(Collectors.toSet());
        assertTrue(used.contains(ADMIN_PERMISSION), "@Permissions.Admin not recognized, check the annotation FQN");
        var outsideScope = used.stream()
                .filter(name -> !ADMIN_SCOPE_PERMISSIONS.contains(name))
                .toList();
        assertFalse(outsideScope.isEmpty(),
                "no permission annotation outside Admin / Maintenance recognized, check the annotation prefix: "
                        + used);
    }

    private static ArchCondition<JavaClass> declareAccess() {
        return new ArchCondition<>("endpoint methods declare admission explicitly") {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                if (item.isAnnotatedWith(ANONYMOUS_API)) {
                    return;
                }
                for (var method : item.getMethods()) {
                    if (Architecture.isEndpointMethod(method) && !declaresAccess(method)) {
                        events.add(SimpleConditionEvent.violated(method,
                                "endpoint declares no admission: " + method.getName() + " (" + item.getName() + ")"));
                    }
                }
            }
        };
    }

    private static ArchCondition<JavaClass> adminVoReturnsAreAdminGated() {
        return new ArchCondition<>(
                "AdminVO-returning endpoints reside in ..api.admin.. and carry @Permissions.Admin or"
                        + " @Permissions.Maintenance") {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                for (var method : item.getMethods()) {
                    if (!Architecture.isEndpointMethod(method) || !mentionsAdminVo(method.getReturnType())) {
                        continue;
                    }
                    if (!JavaClass.Predicates.resideInAPackage("..api.admin..").test(item)) {
                        events.add(SimpleConditionEvent.violated(method,
                                "AdminVO endpoint is outside ..api.admin..: " + method.getName()
                                        + " (" + item.getName() + ")"));
                    }
                    var codes = permissionCodesOf(method);
                    if (!codes.contains("Admin") && !codes.contains("Maintenance")) {
                        events.add(SimpleConditionEvent.violated(method,
                                "AdminVO endpoint lacks @Permissions.Admin/Maintenance: " + method.getName()
                                        + " (" + item.getName() + ") -> " + codes));
                    }
                }
            }
        };
    }

    private static ArchCondition<JavaClass> notMixBasicUserWithMachineCodes() {
        return new ArchCondition<>("not mix @Permissions.BasicUser with machine codes") {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                for (var method : item.getMethods()) {
                    if (!Architecture.isEndpointMethod(method)) {
                        continue;
                    }
                    var codes = permissionCodesOf(method);
                    if (codes.contains("BasicUser") && codes.stream().anyMatch(MACHINE_PERMISSION_CODES::contains)) {
                        events.add(SimpleConditionEvent.violated(method,
                                "endpoint mixes @Permissions.BasicUser with a machine code: " + method.getName()
                                        + " (" + item.getName() + ") -> " + codes));
                    }
                }
            }
        };
    }
}
