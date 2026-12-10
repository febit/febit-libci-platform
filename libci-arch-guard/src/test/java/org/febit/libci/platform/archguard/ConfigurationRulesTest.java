/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.archguard;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaAnnotation;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaMember;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import org.springframework.boot.context.properties.source.ConfigurationPropertyName;

import org.febit.libci.platform.workflow.contract.CdcConst;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@LibciArchitectureTest
class ConfigurationRulesTest {

    private static final String CONFIGURATION_PROPERTIES =
            "org.springframework.boot.context.properties.ConfigurationProperties";
    private static final String BEAN = "org.springframework.context.annotation.Bean";
    private static final String AUTOWIRED = "org.springframework.beans.factory.annotation.Autowired";
    private static final String RESOURCE = "jakarta.annotation.Resource";
    private static final String LEGACY_RESOURCE = "javax.annotation.Resource";

    @ArchTest
    static final ArchRule platform_classes_must_not_use_value_annotation =
            noClasses().should().dependOnClassesThat()
                    .haveFullyQualifiedName("org.springframework.beans.factory.annotation.Value")
                    .because("configuration always goes through @ConfigurationProperties records; @Value scatters keys"
                            + " and cannot be validated (architecture \"configuration management\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule injection_must_be_constructor_only =
            classes().should(notUseFieldOrSetterInjection())
                    .because("constructor injection keeps dependencies explicit and testable; field and setter"
                            + " injection hide dependencies and can bind request parameters as ModelAttribute"
                            + " (architecture \"configuration management\"; spring \"red lines\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule bean_methods_must_reside_in_config_packages =
            methods().that().areAnnotatedWith(BEAN)
                    .should().beDeclaredInClassesThat().resideInAPackage("..config..")
                    .because("manual wiring is centralized in config packages; scattering it makes the wiring graph"
                            + " non-enumerable (architecture \"configuration management\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule configuration_properties_must_reside_in_config_packages =
            classes().that().areAnnotatedWith(CONFIGURATION_PROPERTIES)
                    .should().resideInAPackage("..config..")
                    .because("configuration properties live in config packages so wiring points and review surfaces stay"
                            + " enumerable (architecture \"configuration management\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule configuration_properties_must_be_validated =
            classes().that().areAnnotatedWith(CONFIGURATION_PROPERTIES)
                    .should().beAnnotatedWith("org.springframework.validation.annotation.Validated")
                    .because("a missing configuration field must fail at startup, not surface as null / 0 at runtime"
                            + " (architecture \"configuration management\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule configuration_property_fields_must_be_boxed =
            classes().that().areAnnotatedWith(CONFIGURATION_PROPERTIES)
                    .should(useBoxedTypes())
                    .because("primitives silently become 0/false when configuration is missing; boxed types pair with"
                            + " @NotNull to fail fast (architecture \"configuration management\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule configuration_properties_must_be_records =
            classes().that().areAnnotatedWith(CONFIGURATION_PROPERTIES)
                    .should(beRecords())
                    .because("configuration is always a record + @ConfigurationProperties: immutable and validated at"
                            + " construction (architecture \"configuration management\")")
                    .allowEmptyShould(false);

    private static final String ANCHOR_SUFFIX = "Anchor";
    private static final String CONFIGURATION_PROPERTIES_SCAN =
            "org.springframework.boot.context.properties.ConfigurationPropertiesScan";
    private static final String ENABLE_CONFIGURATION_PROPERTIES =
            "org.springframework.boot.context.properties.EnableConfigurationProperties";
    private static final Set<String> WIRING_ANNOTATIONS = Set.of(
            Architecture.COMPONENT,
            CONFIGURATION_PROPERTIES,
            BEAN
    );
    private static final DescribedPredicate<JavaClass> IN_CONTRACT_MODULES =
            new DescribedPredicate<>("classes in libci-common or libci-workflow-contract") {
                @Override
                public boolean test(JavaClass javaClass) {
                    var module = PlatformModule.resolve(javaClass.getName()).orElse(null);
                    return module == PlatformModule.COMMON || module == PlatformModule.WORKFLOW_CONTRACT;
                }
            };

    @ArchTest
    static final ArchRule contract_modules_must_not_declare_spring_beans =
            classes().that(IN_CONTRACT_MODULES)
                    .should(notDeclareSpringBeans())
                    .because("libci-common and libci-workflow-contract are the shared contract modules; beans and"
                            + " @ConfigurationProperties belong to the applications / libci-boot, so the lowest layer"
                            + " never owns Spring wiring (spec-libci-arch \"backend module split\")")
                    .allowEmptyShould(false);

    @ArchTest
    static void sentinel_configuration_properties_are_anchored(JavaClasses classes) {
        var anchorPackages = classes.stream()
                .filter(javaClass -> javaClass.getSimpleName().endsWith(ANCHOR_SUFFIX))
                .map(JavaClass::getPackageName)
                .toList();
        var registered = registeredByExplicitOptIn(classes);
        var unanchored = classes.stream()
                .filter(javaClass -> javaClass.isAnnotatedWith(CONFIGURATION_PROPERTIES))
                .filter(javaClass -> !registered.contains(javaClass.getName()))
                .filter(javaClass -> anchorPackages.stream()
                        .noneMatch(root -> isWithin(javaClass.getPackageName(), root)))
                .map(JavaClass::getName)
                .toList();
        assertTrue(unanchored.isEmpty(),
                "props without a config Anchor in an enclosing package, so the scan never picks them up: "
                        + unanchored);
    }

    @ArchTest
    static void sentinel_config_anchors_are_referenced_by_scans(JavaClasses classes) {
        var referenced = classes.stream()
                .filter(javaClass -> javaClass.isAnnotatedWith(CONFIGURATION_PROPERTIES_SCAN))
                .flatMap(javaClass -> classValues(
                        javaClass.getAnnotationOfType(CONFIGURATION_PROPERTIES_SCAN), "basePackageClasses").stream())
                .collect(Collectors.toSet());
        var unreferenced = classes.stream()
                .filter(javaClass -> javaClass.getSimpleName().endsWith(ANCHOR_SUFFIX))
                .map(JavaClass::getName)
                .filter(name -> !referenced.contains(name))
                .toList();
        assertTrue(unreferenced.isEmpty(),
                "config Anchors not referenced by any @ConfigurationPropertiesScan: " + unreferenced);
    }

    @ArchTest
    static void conditional_flags_must_stay_outside_configuration_prefixes(JavaClasses classes) {
        var prefixes = classes.stream()
                .filter(javaClass -> javaClass.isAnnotatedWith(CONFIGURATION_PROPERTIES))
                .flatMap(javaClass -> {
                    var annotation = javaClass.getAnnotationOfType(CONFIGURATION_PROPERTIES);
                    var values = RuleSupport.stringValues(annotation.get("prefix").orElse(null));
                    return values.isEmpty()
                            ? RuleSupport.stringValues(annotation.get("value").orElse(null)).stream()
                            : values.stream();
                })
                .map(ConfigurationPropertyName::of)
                .toList();
        var violations = new ArrayList<String>();
        for (var javaClass : classes) {
            for (var annotation : javaClass.getAnnotations()) {
                collectConditionalKeyViolation(javaClass, annotation, prefixes, violations);
            }
            for (var method : javaClass.getMethods()) {
                for (var annotation : method.getAnnotations()) {
                    collectConditionalKeyViolation(javaClass, annotation, prefixes, violations);
                }
            }
        }
        assertTrue(violations.isEmpty(),
                "@ConditionalOnProperty flags must stay outside @ConfigurationProperties prefixes; strict binding"
                        + " reports unbound child keys as startup errors: " + violations);
    }

    private static ArchCondition<JavaClass> notUseFieldOrSetterInjection() {
        return new ArchCondition<>("use constructor injection only, not field or setter injection") {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                for (var field : item.getFields()) {
                    if (isInjectionAnnotation(field)) {
                        events.add(SimpleConditionEvent.violated(field,
                                "field injection: " + item.getName() + "." + field.getName()));
                    }
                }
                for (var method : item.getMethods()) {
                    if (method.isConstructor()) {
                        continue;
                    }
                    if (isInjectionAnnotation(method)) {
                        events.add(SimpleConditionEvent.violated(method,
                                "setter injection: " + item.getName() + "." + method.getName()));
                    }
                }
            }
        };
    }

    private static boolean isInjectionAnnotation(JavaMember element) {
        return element.isAnnotatedWith(AUTOWIRED)
                || element.isAnnotatedWith(RESOURCE)
                || element.isAnnotatedWith(LEGACY_RESOURCE);
    }

    private static ArchCondition<JavaClass> useBoxedTypes() {
        return new ArchCondition<>("configuration components use boxed types") {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                for (var field : item.getFields()) {
                    if (!field.getModifiers().contains(JavaModifier.STATIC) && field.getRawType().isPrimitive()) {
                        events.add(SimpleConditionEvent.violated(field,
                                "configuration field is a primitive type: " + field.getName() + " (" + item.getName()
                                        + ")"));
                    }
                }
            }
        };
    }

    private static ArchCondition<JavaClass> beRecords() {
        return new ArchCondition<>("be declared as a record") {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                if (!item.isRecord()) {
                    events.add(SimpleConditionEvent.violated(item,
                            item.getName() + " is a configuration properties class but not a record"));
                }
            }
        };
    }

    private static ArchCondition<JavaClass> notDeclareSpringBeans() {
        return new ArchCondition<>("declare no Spring beans or configuration properties") {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                if (item.isAnnotation()) {
                    return;
                }
                var found = new ArrayList<String>();
                collectWiringAnnotations(item.getAnnotations(), found);
                for (var method : item.getMethods()) {
                    collectWiringAnnotations(method.getAnnotations(), found);
                }
                for (var field : item.getFields()) {
                    collectWiringAnnotations(field.getAnnotations(), found);
                }
                if (!found.isEmpty()) {
                    events.add(SimpleConditionEvent.violated(item,
                            "contract modules must not declare Spring wiring: " + item.getName() + " -> " + found));
                }
            }
        };
    }

    private static void collectWiringAnnotations(Set<? extends JavaAnnotation<?>> annotations, List<String> found) {
        for (var annotation : annotations) {
            var type = annotation.getRawType();
            if (WIRING_ANNOTATIONS.contains(type.getName()) || type.isMetaAnnotatedWith(Architecture.COMPONENT)) {
                found.add(type.getName());
            }
        }
    }

    private static Set<String> registeredByExplicitOptIn(JavaClasses classes) {
        return classes.stream()
                .filter(javaClass -> javaClass.isAnnotatedWith(ENABLE_CONFIGURATION_PROPERTIES))
                .flatMap(javaClass -> classValues(
                        javaClass.getAnnotationOfType(ENABLE_CONFIGURATION_PROPERTIES), "value").stream())
                .collect(Collectors.toSet());
    }

    private static List<String> classValues(JavaAnnotation<?> annotation, String attribute) {
        var value = annotation.get(attribute).orElse(null);
        if (value instanceof Object[] array) {
            return Arrays.stream(array)
                    .filter(JavaClass.class::isInstance)
                    .map(JavaClass.class::cast)
                    .map(JavaClass::getName)
                    .toList();
        }
        return value instanceof JavaClass javaClass ? List.of(javaClass.getName()) : List.of();
    }

    private static void collectConditionalKeyViolation(JavaClass owner, JavaAnnotation<?> annotation,
                                                       List<ConfigurationPropertyName> prefixes, List<String> violations) {
        var conditional = "org.springframework.boot.autoconfigure.condition.ConditionalOnProperty";
        if (!conditional.equals(annotation.getRawType().getName())) {
            return;
        }
        var prefix = annotation.get("prefix").map(String.class::cast).orElse("");
        var names = annotation.get("name").orElseGet(() -> annotation.get("value").orElse(null));
        for (var name : RuleSupport.stringValues(names)) {
            var fullKey = prefix.isEmpty() ? name : prefix + "." + name;
            var bound = prefixes.stream()
                    .anyMatch(prefixName -> prefixName.isAncestorOf(ConfigurationPropertyName.of(fullKey)));
            if (bound) {
                violations.add(owner.getName() + " -> " + fullKey);
            }
        }
    }

    private static boolean isWithin(String packageName, String root) {
        return packageName.equals(root) || packageName.startsWith(root + ".");
    }

    @ArchTest
    static void cdc_routing_keys_match_deployment_configs(JavaClasses classes) throws IOException {
        var expected = Set.of(
                CdcConst.RoutingKeys.PIPELINES,
                CdcConst.RoutingKeys.STAGES,
                CdcConst.RoutingKeys.JOBS,
                CdcConst.RoutingKeys.RELATIONS,
                CdcConst.RoutingKeys.RUNNERS
        );
        var pattern = Pattern.compile("^\\s*routing_key:\\s*\"([^\"]+)\"\\s*$", Pattern.MULTILINE);
        for (var relative : List.of(
                "devenv/etcd-cdc/config/config.yaml.d/10-workflow.yaml",
                "quickstart/etcd-cdc/config/config.yaml.d/10-workflow.yaml")) {
            var actual = new HashSet<String>();
            var matcher = pattern.matcher(Files.readString(configFile(relative)));
            while (matcher.find()) {
                actual.add(matcher.group(1));
            }
            assertEquals(expected, actual, relative);
        }
    }

    @ArchTest
    static void cdc_exchange_matches_across_apps_and_deployment(JavaClasses classes) throws IOException {
        var appPattern = Pattern.compile("^\\s*exchange:\\s*(\\S+)\\s*$", Pattern.MULTILINE);
        var baseline = firstValue(Files.readString(configFile(
                "libci-workflow/src/main/resources/libci-workflow.yml")), appPattern);
        for (var relative : List.of(
                "libci-console/src/main/resources/libci-console.yml",
                "libci-integration-modules/runner-coordinator/src/main/resources/libci-runner-coordinator.yml")) {
            assertEquals(baseline, firstValue(Files.readString(configFile(relative)), appPattern), relative);
        }
        var cdcPattern = Pattern.compile("^\\s*exchange_name:\\s*\"([^\"]+)\"\\s*$", Pattern.MULTILINE);
        for (var relative : List.of(
                "devenv/etcd-cdc/config/config.yaml",
                "quickstart/etcd-cdc/config/config.yaml")) {
            assertEquals(baseline, firstValue(Files.readString(configFile(relative)), cdcPattern), relative);
        }
    }

    private static String firstValue(String text, Pattern pattern) {
        var matcher = pattern.matcher(text);
        assertTrue(matcher.find(), "no value matched by " + pattern.pattern());
        return matcher.group(1);
    }

    private static Path configFile(String relative) {
        var dir = Path.of("").toAbsolutePath();
        while (dir != null) {
            var candidate = dir.resolve(relative);
            if (Files.exists(candidate)) {
                return candidate;
            }
            dir = dir.getParent();
        }
        throw new IllegalStateException("config file not found: " + relative);
    }
}
