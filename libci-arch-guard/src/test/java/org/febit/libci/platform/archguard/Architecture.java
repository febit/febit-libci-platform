/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.archguard;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaMethod;

import java.util.Arrays;

final class Architecture {

    static final String JSON_API_MAPPING = "org.febit.libci.platform.common.web.JsonApiMapping";

    static final String REQUEST_MAPPING = "org.springframework.web.bind.annotation.RequestMapping";

    static final String REST_CONTROLLER = "org.springframework.web.bind.annotation.RestController";

    static final String CONTROLLER = "org.springframework.stereotype.Controller";

    static final String COMPONENT = "org.springframework.stereotype.Component";

    static final String SERVICE = "org.springframework.stereotype.Service";

    static final String REPOSITORY = "org.springframework.stereotype.Repository";

    static final String WEB_MAPPING_PACKAGE = "org.springframework.web.bind.annotation.";

    static final String PERMISSIONS = "org.febit.libci.platform.common.auth.Permissions$";

    static final DescribedPredicate<JavaClass> ENDPOINT = new DescribedPredicate<>("HTTP endpoints") {
        @Override
        public boolean test(JavaClass javaClass) {
            if (javaClass.isAnnotation()) {
                return false;
            }
            return javaClass.isAnnotatedWith(JSON_API_MAPPING)
                    || javaClass.isAnnotatedWith(REST_CONTROLLER)
                    || javaClass.isAnnotatedWith(CONTROLLER)
                    || javaClass.getMethods().stream().anyMatch(Architecture::isEndpointMethod);
        }
    };

    private Architecture() {
    }

    /**
     * Layer detection inside the platform: only {@code .<layer>.} in platform packages counts, so
     * {@code org.eclipse.jgit.api} is not included.
     */
    static DescribedPredicate<JavaClass> inLayers(String... layers) {
        return new DescribedPredicate<>("platform layers " + String.join("/", layers)) {
            @Override
            public boolean test(JavaClass javaClass) {
                return Arrays.stream(layers)
                        .anyMatch(layer -> PlatformModule.inLayer(javaClass.getName(), layer));
            }
        };
    }

    static boolean isEndpointMethod(JavaMethod method) {
        return method.getAnnotations().stream()
                .map(annotation -> annotation.getRawType().getName())
                .anyMatch(name -> name.startsWith(WEB_MAPPING_PACKAGE)
                        && name.endsWith("Mapping"));
    }
}
