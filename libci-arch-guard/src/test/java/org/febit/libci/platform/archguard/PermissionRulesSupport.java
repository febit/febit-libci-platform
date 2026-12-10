/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.archguard;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaType;
import org.febit.boot.permission.Permission;

import org.febit.libci.platform.common.auth.PermissionCodes;
import org.febit.libci.platform.common.auth.Permissions;

import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static com.tngtech.archunit.core.domain.JavaClass.Predicates.simpleNameEndingWith;

final class PermissionRulesSupport {

    private PermissionRulesSupport() {
    }

    static final String ANONYMOUS_API = "org.febit.boot.permission.AnonymousApi";
    static final String ADMIN_PERMISSION = Architecture.PERMISSIONS + "Admin";
    static final Set<String> ADMIN_SCOPE_PERMISSIONS = Set.of(
            ADMIN_PERMISSION,
            Architecture.PERMISSIONS + "Maintenance"
    );

    /**
     * An account subject hits the BASIC_USER short-circuit in PermissionVerifierImpl.isAllow, so mixing BasicUser with
     * any of these codes would let accounts bypass the machine-code requirement.
     */
    static final Set<String> MACHINE_PERMISSION_CODES = workloadPermissionCodes();

    private static final String ACCESS = "org.febit.libci.platform.common.domain.access.Access";
    private static final DescribedPredicate<JavaClass> ADMIN_VO = simpleNameEndingWith("AdminVO");

    static final String WEB_REQUEST_APP_AUTH_RESOLVER =
            "org.febit.libci.platform.common.auth.WebRequestAppAuthResolver";
    static final String PROFILE = "org.springframework.context.annotation.Profile";
    static final String CONDITIONAL_ON_PROPERTY =
            "org.springframework.boot.autoconfigure.condition.ConditionalOnProperty";
    static final String FAKE_AUTH_PROPERTY = "app.fake-auth.enabled";

    /**
     * Standard credential-verifying resolvers are always-on by design; every other implementation must be
     * {@code @Profile}-gated so it cannot activate in all profiles.
     */
    static final Set<String> STANDARD_AUTH_RESOLVERS = Set.of(
            "org.febit.libci.platform.boot.auth.BearerJwtWebRequestAppAuthResolver",
            "org.febit.libci.platform.runner.coordinator.component.GitlabTokensWebRequestAppAuthResolver"
    );

    static final DescribedPredicate<JavaClass> WEB_REQUEST_APP_AUTH_RESOLVER_IMPL =
            new DescribedPredicate<>("WebRequestAppAuthResolver implementations") {
                @Override
                public boolean test(JavaClass javaClass) {
                    if (javaClass.isInterface() || javaClass.isAnnotation() || javaClass.isEnum()) {
                        return false;
                    }
                    return javaClass.getAllRawInterfaces().stream()
                            .anyMatch(i -> WEB_REQUEST_APP_AUTH_RESOLVER.equals(i.getName())
                                    || i.getName().startsWith(WEB_REQUEST_APP_AUTH_RESOLVER + "$"));
                }
            };

    static DescribedPredicate<JavaClass> implementsAccess() {
        return new DescribedPredicate<>("Access implementations") {
            @Override
            public boolean test(JavaClass javaClass) {
                return !javaClass.isInterface()
                        && javaClass.getAllRawInterfaces().stream()
                        .anyMatch(i -> ACCESS.equals(i.getName()));
            }
        };
    }

    static DescribedPredicate<JavaClass> outsideAdminScope() {
        return new DescribedPredicate<>("permission gates outside Admin / Maintenance") {
            @Override
            public boolean test(JavaClass javaClass) {
                var name = javaClass.getName();
                return ANONYMOUS_API.equals(name)
                        || name.startsWith(Architecture.PERMISSIONS) && !ADMIN_SCOPE_PERMISSIONS.contains(name);
            }
        };
    }

    private static Set<String> workloadPermissionCodes() {
        return Arrays.stream(Permissions.class.getDeclaredClasses())
                .filter(Class::isAnnotation)
                .map(type -> Map.entry(type, type.getAnnotation(Permission.class)))
                .filter(entry -> entry.getValue() != null)
                .filter(entry -> PermissionCodes.WORKLOAD_CODES.contains(permissionCode(entry.getValue())))
                .map(entry -> entry.getKey().getSimpleName())
                .collect(Collectors.toUnmodifiableSet());
    }

    private static String permissionCode(Permission permission) {
        return permission.module() + permission.separator()
                + permission.resource() + permission.separator()
                + permission.action();
    }

    static Set<String> permissionCodesOf(JavaMethod method) {
        return method.getAnnotations().stream()
                .map(annotation -> annotation.getRawType().getName())
                .filter(name -> name.startsWith(Architecture.PERMISSIONS))
                .map(name -> name.substring(Architecture.PERMISSIONS.length()))
                .collect(Collectors.toSet());
    }

    static boolean declaresAccess(JavaMethod method) {
        return method.getAnnotations().stream()
                .map(annotation -> annotation.getRawType().getName())
                .anyMatch(name -> ANONYMOUS_API.equals(name) || name.startsWith(Architecture.PERMISSIONS));
    }

    static boolean mentionsAdminVo(JavaType type) {
        return RuleSupport.mentionsType(type, ADMIN_VO);
    }

    static boolean containsLocalProfile(Object value) {
        return value instanceof Object[] array && Arrays.stream(array).anyMatch("local"::equals);
    }

    static boolean containsFakeProperty(Object value) {
        return value instanceof Object[] array && Arrays.stream(array).anyMatch(FAKE_AUTH_PROPERTY::equals);
    }
}
