/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.archguard;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;

import static com.tngtech.archunit.core.domain.JavaClass.Predicates.simpleNameEndingWith;
import static org.febit.libci.platform.archguard.Architecture.inLayers;

final class LayerPredicates {

    private LayerPredicates() {
    }

    private static final DescribedPredicate<JavaClass> IN_PLATFORM =
            new DescribedPredicate<>("classes in platform packages") {
                @Override
                public boolean test(JavaClass javaClass) {
                    return javaClass.getName().startsWith(PlatformModule.BASE_PACKAGE + ".");
                }
            };

    static final DescribedPredicate<JavaClass> SERVICE_LAYER =
            inLayers("service").or(simpleNameEndingWith("Service").and(IN_PLATFORM));

    static final DescribedPredicate<JavaClass> ASSEMBLER_LAYER =
            inLayers("assembler").or(simpleNameEndingWith("Assembler").and(IN_PLATFORM));

    static final DescribedPredicate<JavaClass> DAO = simpleNameEndingWith("Dao").and(IN_PLATFORM);

    static final DescribedPredicate<JavaClass> REPOSITORY_AGGREGATE =
            new DescribedPredicate<>("Repo (Spring-managed aggregate root)") {
                @Override
                public boolean test(JavaClass javaClass) {
                    return javaClass.isAnnotatedWith(Architecture.REPOSITORY) && !DAO.test(javaClass);
                }
            };

    static final DescribedPredicate<JavaClass> JOOQ_DSL = new DescribedPredicate<>("jOOQ DSL") {
        @Override
        public boolean test(JavaClass javaClass) {
            var packageName = javaClass.getPackageName();
            return ("org.jooq".equals(packageName) || packageName.startsWith("org.jooq."))
                    && !packageName.startsWith("org.jooq.exception");
        }
    };

    static final DescribedPredicate<JavaClass> UPPER_LAYERS = inLayers("api", "service");

    static final DescribedPredicate<JavaClass> COMPONENT_BEAN =
            new DescribedPredicate<>("Spring-managed class in component") {
                @Override
                public boolean test(JavaClass javaClass) {
                    return inLayers("component").test(javaClass)
                            && (javaClass.isAnnotatedWith(Architecture.COMPONENT)
                            || javaClass.isAnnotatedWith(Architecture.SERVICE));
                }
            };

    private static final DescribedPredicate<JavaClass> CRYPTO_SERVICE =
            SERVICE_LAYER.and(inLayers("crypto"));

    private static final DescribedPredicate<JavaClass> ORCHESTRATION_SERVICE =
            SERVICE_LAYER.and(DescribedPredicate.not(CRYPTO_SERVICE));

    static final DescribedPredicate<JavaClass> ORCHESTRATION_LAYERS =
            inLayers("api", "service", "lifecycle", "planner")
                    .or(COMPONENT_BEAN)
                    .or(ORCHESTRATION_SERVICE);
}
