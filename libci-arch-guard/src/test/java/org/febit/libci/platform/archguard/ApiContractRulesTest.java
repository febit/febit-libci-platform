/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.archguard;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaParameterizedType;
import com.tngtech.archunit.core.domain.JavaType;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import org.febit.libci.platform.common.web.JsonApiMapping;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static org.febit.libci.platform.archguard.Architecture.inLayers;
import static org.junit.jupiter.api.Assertions.assertTrue;

@LibciArchitectureTest
class ApiContractRulesTest {

    @ArchTest
    static final ArchRule api_mappings_must_reside_under_api_prefix =
            classes().that(Architecture.ENDPOINT)
                    .should(mapUnderApiPrefix())
                    .because("all endpoints are mounted under the /api prefix so routing and admission keep a single entry"
                            + " (spec-libci-arch \"endpoint shapes and protocol mirroring\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule json_apis_must_carry_openapi_tag =
            classes().that(Architecture.ENDPOINT)
                    .should().beAnnotatedWith("io.swagger.v3.oas.annotations.tags.Tag")
                    .because("@Tag gives stable grouping, so the OpenAPI document does not scatter"
                            + " (spec-libci-arch \"endpoint shapes and protocol mirroring\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule console_api_paths_must_be_kebab_case =
            classes().that(Architecture.ENDPOINT)
                    .should(useKebabCasePaths())
                    .because("console paths use kebab-case; runner v4 mirrors an external protocol and is exempted by"
                            + " package (spec-libci-arch \"endpoint shapes and protocol mirroring\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule api_methods_must_return_wrapped_responses =
            classes().that(Architecture.ENDPOINT)
                    .should(returnWrappedResponses())
                    .because("endpoints wrap responses in IResponse; the v4 protocol and SSE streams are established"
                            + " exceptions (spec-libci-arch \"endpoint shapes and protocol mirroring\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule workflow_internal_endpoints_use_client_visible_signatures =
            classes().that(Architecture.ENDPOINT)
                    .should(useClientVisibleSignatures())
                    .because("generated Wf*Api compiles against workflow-contract; implementation-module parameter types"
                            + " break consumers, and sealed response data carries no subtype metadata for Jackson"
                            + " (spec-libci-arch \"service-to-service calls\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule api_classes_must_not_declare_persistence_objects =
            classes().that().resideInAPackage("..api..")
                    .should(notDeclarePersistenceObjects())
                    .because("endpoints only accept VO/Form: fields, parameters and returns never declare PO"
                            + " (spec-libci-arch \"dedicated prohibitions\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule non_json_channels_must_not_be_json_mapped =
            classes().that(Architecture.ENDPOINT)
                    .should(notMountNonJsonChannelsOnJsonApi())
                    .because("@JsonApiMapping defaults to produces=application/json; mounting SSE / stream methods"
                            + " on it conflicts at request mapping and breaks the channel"
                            + " (spring \"web-api\" output shapes)")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule non_json_channels_must_not_return_wrapped_responses =
            classes().that(Architecture.ENDPOINT)
                    .should(notWrapNonJsonChannels())
                    .because("SSE / file streams must not be wrapped in IResponse; the front-end unwrap then parses"
                            + " the event stream as JSON and breaks (spring \"web-api\" output shapes)")
                    .allowEmptyShould(false);

    private static final DescribedPredicate<JavaClass> V4_PROTOCOL_ENDPOINT =
            new DescribedPredicate<>("runner-coordinator api layer (GitLab v4 protocol mirror)") {
                @Override
                public boolean test(JavaClass javaClass) {
                    return RuleSupport.inModule(PlatformModule.RUNNER_COORDINATOR).test(javaClass)
                            && inLayers("api").test(javaClass);
                }
            };

    @ArchTest
    static final ArchRule json_apis_must_implement_ibasic_api =
            classes().that().areAnnotatedWith(Architecture.JSON_API_MAPPING)
                    .and(DescribedPredicate.not(V4_PROTOCOL_ENDPOINT))
                    .should().beAssignableTo(IBasicApi.class)
                    .because("responses wrap in IBasicApi; the GitLab v4 protocol mirror defines its own response shape"
                            + " (spec-libci-arch \"endpoint shapes and protocol mirroring\")")
                    .allowEmptyShould(false);

    private static final String PERSISTENCE_PACKAGE = "org.febit.libci.platform.jmodel.po";
    private static final Pattern KEBAB_SEGMENT = Pattern.compile("[a-z0-9]+(?:-[a-z0-9]+)*");

    private static final DescribedPredicate<JavaClass> IS_PERSISTENCE_OBJECT =
            new DescribedPredicate<>("persistence object (jmodel.po)") {
                @Override
                public boolean test(JavaClass javaClass) {
                    return javaClass.getPackageName().startsWith(PERSISTENCE_PACKAGE);
                }
            };

    private static boolean declaresPersistenceObject(JavaType type) {
        return RuleSupport.mentionsType(type, IS_PERSISTENCE_OBJECT);
    }

    private static ArchCondition<JavaClass> notDeclarePersistenceObjects() {
        return new ArchCondition<>("not declare PO-typed fields, parameters or returns") {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                for (var field : item.getFields()) {
                    if (declaresPersistenceObject(field.getType())) {
                        events.add(SimpleConditionEvent.violated(field,
                                "field " + field.getName() + " declares a PO (" + item.getName() + ")"));
                    }
                }
                for (var method : item.getMethods()) {
                    if (declaresPersistenceObject(method.getReturnType())) {
                        events.add(SimpleConditionEvent.violated(method,
                                "return type declares a PO: " + method.getName() + " (" + item.getName() + ")"));
                    }
                    for (var parameter : method.getParameters()) {
                        if (declaresPersistenceObject(parameter.getType())) {
                            events.add(SimpleConditionEvent.violated(method,
                                    "parameter #" + parameter.getIndex() + " declares a PO: " + method.getName()
                                            + " (" + item.getName() + ")"));
                        }
                    }
                }
            }
        };
    }

    private static ArchCondition<JavaClass> useKebabCasePaths() {
        return new ArchCondition<>("console endpoint paths are kebab-case") {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                if (V4_PROTOCOL_ENDPOINT.test(item)) {
                    return;
                }
                for (var path : endpointPaths(item)) {
                    for (var segment : path.split("/")) {
                        if (segment.isEmpty() || "-".equals(segment)
                                || (segment.startsWith("{") && segment.endsWith("}"))) {
                            continue;
                        }
                        if (!KEBAB_SEGMENT.matcher(segment).matches()) {
                            events.add(SimpleConditionEvent.violated(item,
                                    "endpoint path segment is not kebab-case: " + segment + " in " + path
                                            + " (" + item.getName() + ")"));
                        }
                    }
                }
            }
        };
    }

    private static final String CONTRACT_PACKAGE = "org.febit.libci.platform.workflow.contract";
    private static final Set<String> PRIMITIVES =
            Set.of("boolean", "byte", "short", "int", "long", "char", "float", "double");

    private static final DescribedPredicate<JavaClass> SEALED =
            new DescribedPredicate<>("sealed type") {
                @Override
                public boolean test(JavaClass javaClass) {
                    return javaClass.reflect().isSealed();
                }
            };

    private static ArchCondition<JavaClass> useClientVisibleSignatures() {
        return new ArchCondition<>("workflow internal endpoints use client-visible signatures") {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                if (!RuleSupport.inModule(PlatformModule.WORKFLOW).test(item)) {
                    return;
                }
                for (var method : item.getMethods()) {
                    if (!Architecture.isEndpointMethod(method)
                            || !PermissionRulesSupport.permissionCodesOf(method).contains("Internal")) {
                        continue;
                    }
                    for (var parameter : method.getParameters()) {
                        var type = parameter.getType().toErasure();
                        if (!isClientVisible(type)) {
                            events.add(SimpleConditionEvent.violated(method,
                                    "workflow internal endpoint parameter type is not client-visible: "
                                            + type.getName() + " (" + item.getName() + "." + method.getName() + ")"));
                        }
                    }
                    var returnType = method.getReturnType();
                    if (returnType instanceof JavaParameterizedType parameterized
                            && returnType.toErasure().isAssignableTo(IResponse.class)) {
                        for (var argument : parameterized.getActualTypeArguments()) {
                            if (RuleSupport.mentionsType(argument, SEALED)) {
                                events.add(SimpleConditionEvent.violated(method,
                                        "workflow internal endpoint returns sealed data: " + argument.getName()
                                                + " (" + item.getName() + "." + method.getName() + ")"));
                            }
                        }
                    }
                }
            }
        };
    }

    private static boolean isClientVisible(JavaClass type) {
        if (type.isArray()) {
            return isClientVisible(type.getComponentType());
        }
        var name = type.getName();
        return PRIMITIVES.contains(name)
                || name.startsWith("java.")
                || name.startsWith(CONTRACT_PACKAGE + ".");
    }

    private static ArchCondition<JavaClass> returnWrappedResponses() {
        return new ArchCondition<>("endpoint methods return wrapped responses") {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                for (var method : item.getMethods()) {
                    if (!Architecture.isEndpointMethod(method) || isNonJsonChannel(method)) {
                        continue;
                    }
                    var returnType = method.getRawReturnType();
                    if (!returnType.toErasure().isAssignableTo(IResponse.class)) {
                        events.add(SimpleConditionEvent.violated(method,
                                "endpoint returns an unwrapped type: " + method.getName() + " -> "
                                        + returnType.getSimpleName() + " (" + item.getName() + ")"));
                    }
                }
            }
        };
    }

    private static ArchCondition<JavaClass> notMountNonJsonChannelsOnJsonApi() {
        return new ArchCondition<>("not mount non-JSON channels on @JsonApiMapping classes") {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                if (!item.isAnnotatedWith(Architecture.JSON_API_MAPPING)) {
                    return;
                }
                for (var method : item.getMethods()) {
                    if (Architecture.isEndpointMethod(method) && isNonJsonChannel(method)) {
                        events.add(SimpleConditionEvent.violated(method,
                                "@JsonApiMapping class declares a non-JSON channel: " + item.getName() + "."
                                        + method.getName() + " -> " + method.getRawReturnType().getName()));
                    }
                }
            }
        };
    }

    private static ArchCondition<JavaClass> notWrapNonJsonChannels() {
        return new ArchCondition<>("not wrap non-JSON channels in IResponse") {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                for (var method : item.getMethods()) {
                    if (!Architecture.isEndpointMethod(method) || !isNonJsonChannel(method)) {
                        continue;
                    }
                    if (method.getRawReturnType().toErasure().isAssignableTo(IResponse.class)) {
                        events.add(SimpleConditionEvent.violated(method,
                                "non-JSON channel wrapped in IResponse: " + item.getName() + "." + method.getName()));
                    }
                }
            }
        };
    }

    private static boolean isNonJsonChannel(JavaMethod method) {
        var returnType = method.getRawReturnType();
        if ("void".equals(returnType.getSimpleName())
                || returnType.toErasure().isAssignableTo(SseEmitter.class)
                || returnType.toErasure().isAssignableTo(ResponseEntity.class)) {
            return true;
        }
        return method.getAnnotations().stream()
                .filter(annotation -> {
                    var name = annotation.getRawType().getName();
                    return name.startsWith(Architecture.WEB_MAPPING_PACKAGE) && name.endsWith("Mapping");
                })
                .flatMap(annotation -> RuleSupport.stringValues(annotation.get("produces").orElse(null)).stream())
                .anyMatch(produces -> !produces.isBlank() && !"application/json".equals(produces));
    }

    private static ArchCondition<JavaClass> mapUnderApiPrefix() {
        return new ArchCondition<>("mount endpoints under the /api prefix") {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                for (var path : mountedPaths(item)) {
                    if (!path.startsWith("/api/")) {
                        events.add(SimpleConditionEvent.violated(item,
                                "endpoint path is not under /api: " + path + " (" + item.getName() + ")"));
                    }
                }
            }
        };
    }

    private static List<String> mountedPaths(JavaClass item) {
        var prefixes = classLevelPaths(item);
        if (prefixes.isEmpty()) {
            prefixes = List.of("");
        }
        var paths = new ArrayList<String>();
        for (var method : item.getMethods()) {
            if (!Architecture.isEndpointMethod(method)) {
                continue;
            }
            var methodPaths = methodPaths(method);
            if (methodPaths.isEmpty()) {
                paths.addAll(prefixes);
                continue;
            }
            for (var prefix : prefixes) {
                for (var path : methodPaths) {
                    paths.add(joinPath(prefix, path));
                }
            }
        }
        return paths;
    }

    private static List<String> endpointPaths(JavaClass item) {
        var paths = new ArrayList<>(classLevelPaths(item));
        for (var method : item.getMethods()) {
            if (Architecture.isEndpointMethod(method)) {
                paths.addAll(methodPaths(method));
            }
        }
        return paths;
    }

    private static List<String> methodPaths(JavaMethod method) {
        var paths = new ArrayList<String>();
        for (var annotation : method.getAnnotations()) {
            var name = annotation.getRawType().getName();
            if (!name.startsWith(Architecture.WEB_MAPPING_PACKAGE) || !name.endsWith("Mapping")) {
                continue;
            }
            paths.addAll(RuleSupport.stringValues(annotation.get("value").orElse(null)));
            paths.addAll(RuleSupport.stringValues(annotation.get("path").orElse(null)));
        }
        return paths;
    }

    private static String joinPath(String prefix, String path) {
        if (prefix.isEmpty()) {
            return path;
        }
        if (path.isEmpty()) {
            return prefix;
        }
        if (prefix.endsWith("/")) {
            return prefix + (path.startsWith("/") ? path.substring(1) : path);
        }
        return path.startsWith("/") ? prefix + path : prefix + "/" + path;
    }

    private static List<String> classLevelPaths(JavaClass item) {
        if (item.isAnnotatedWith(Architecture.JSON_API_MAPPING)) {
            var mapping = item.getAnnotationOfType(JsonApiMapping.class);
            var paths = new ArrayList<String>(Arrays.asList(mapping.value()));
            paths.addAll(Arrays.asList(mapping.path()));
            return paths;
        }
        var requestMapping = item.getAnnotationOfType(Architecture.REQUEST_MAPPING);
        if (requestMapping == null) {
            return List.of();
        }
        var paths = new ArrayList<>(RuleSupport.stringValues(requestMapping.get("value").orElse(null)));
        paths.addAll(RuleSupport.stringValues(requestMapping.get("path").orElse(null)));
        return paths;
    }

    @ArchTest
    static void sentinel_plain_controller_endpoints_are_recognized(JavaClasses classes) {
        assertTrue(classes.stream().anyMatch(javaClass -> !javaClass.isAnnotation()
                        && javaClass.isAnnotatedWith(Architecture.CONTROLLER)
                        && !javaClass.isAnnotatedWith(Architecture.JSON_API_MAPPING)),
                "no plain @Controller endpoint recognized; binary / SSE channels are not covered");
        assertTrue(classes.stream()
                        .flatMap(javaClass -> javaClass.getMethods().stream())
                        .filter(Architecture::isEndpointMethod)
                        .flatMap(method -> methodPaths(method).stream())
                        .anyMatch(path -> !path.isEmpty()),
                "no method-level endpoint path recognized; /api prefix check would only see class-level paths");
    }

    @ArchTest
    static void sentinel_workflow_internal_endpoints_are_recognized(JavaClasses classes) {
        var recognized = classes.stream()
                .filter(RuleSupport.inModule(PlatformModule.WORKFLOW))
                .flatMap(javaClass -> javaClass.getMethods().stream())
                .filter(Architecture::isEndpointMethod)
                .filter(method -> PermissionRulesSupport.permissionCodesOf(method).contains("Internal"))
                .toList();
        assertTrue(!recognized.isEmpty(),
                "no workflow internal endpoint recognized; client-visible signature check would not run");
    }
}
