/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.archguard;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import java.io.PrintStream;
import java.io.PrintWriter;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.febit.libci.platform.archguard.Architecture.inLayers;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@LibciArchitectureTest
class CodingRulesTest {

    private static final String REQUEST_BODY = "org.springframework.web.bind.annotation.RequestBody";

    @ArchTest
    static final ArchRule platform_classes_must_not_write_to_console =
            noClasses().should().accessField(System.class, "out")
                    .orShould().accessField(System.class, "err")
                    .because("logging goes through SLF4J; stdout/stderr is not collected or leveled"
                            + " (AGENTS \"quick self-check\": a swallowed exception must be logged)")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule platform_classes_must_not_print_stack_traces =
            noClasses().should().callMethod(Throwable.class, "printStackTrace")
                    .orShould().callMethod(Throwable.class, "printStackTrace", PrintStream.class)
                    .orShould().callMethod(Throwable.class, "printStackTrace", PrintWriter.class)
                    .because("Throwable.printStackTrace writes to stderr, outside log collection and leveling"
                            + " (reliability \"logging conventions\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule platform_classes_must_not_use_java_util_logging =
            noClasses().should().dependOnClassesThat().resideInAPackage("java.util.logging..")
                    .because("logging goes through SLF4J; JUL bypasses the unified appenders and levels"
                            + " (reliability \"logging conventions\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule platform_classes_must_not_use_log4j_directly =
            noClasses().should().dependOnClassesThat().resideInAnyPackage(
                            "org.apache.log4j..",
                            "org.apache.logging.log4j.."
                    )
                    .because("logging goes through SLF4J; a direct log4j logger bypasses the unified appenders and"
                            + " levels (reliability \"logging conventions\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule platform_classes_must_not_use_lombok_data =
            noClasses().should().beAnnotatedWith("lombok.Data")
                    .because("this repo uses records or explicit @Getter/@Setter; @Data implies @ToString, which"
                            + " concatenates tokens and secrets into toString() (AGENTS \"quick self-check\")")
                    .allowEmptyShould(false);

    @ArchTest
    static void request_input_fields_must_be_boxed(JavaClasses classes) {
        var inputs = classes.stream()
                .filter(Architecture.ENDPOINT)
                .flatMap(endpoint -> endpoint.getMethods().stream())
                .filter(Architecture::isEndpointMethod)
                .flatMap(method -> method.getParameters().stream())
                .filter(parameter -> parameter.isAnnotatedWith(REQUEST_BODY))
                .map(parameter -> parameter.getRawType())
                .distinct()
                .toList();
        assertFalse(inputs.isEmpty(), "no @RequestBody parameter recognized; check the annotation FQN");
        var violations = inputs.stream()
                .flatMap(input -> input.getFields().stream())
                .filter(field -> !field.getModifiers().contains(JavaModifier.STATIC)
                        && field.getRawType().isPrimitive())
                .map(field -> field.getOwner().getName() + "." + field.getName())
                .toList();
        assertTrue(violations.isEmpty(),
                "request input fields use boxed types, so \"absent\" and \"explicitly false/0\" stay distinguishable: "
                        + violations);
    }

    @ArchTest
    static final ArchRule platform_classes_must_not_use_legacy_javax_apis =
            noClasses().should().dependOnClassesThat()
                    .resideInAnyPackage(
                            "javax.persistence..",
                            "javax.validation..",
                            "javax.servlet..",
                            "javax.annotation.."
                    )
                    .because("use jakarta.* consistently: mixing javax makes validation and container hooks silently"
                            + " inactive (AGENTS \"quick self-check\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule nullable_annotations_must_come_from_jspecify =
            noClasses().should().dependOnClassesThat()
                    .haveFullyQualifiedName("org.springframework.lang.Nullable")
                    .orShould().dependOnClassesThat().haveFullyQualifiedName("jakarta.annotation.Nullable")
                    .orShould().dependOnClassesThat().haveFullyQualifiedName("javax.annotation.Nullable")
                    .orShould().dependOnClassesThat().haveFullyQualifiedName("org.springframework.lang.NullMarked")
                    .because("nullability is a JSpecify contract; mixing annotation families makes the same field mean"
                            + " different things to the compiler and to reviewers (coding-java \"nullness\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule static_fields_must_be_final =
            fields().that().areStatic()
                    .should().beFinal()
                    .because("mutable static state is shared across requests and instances; side effects belong to the"
                            + " smallest owner (reliability \"scope containment\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule platform_classes_must_not_use_jackson_2_runtime =
            noClasses().should().dependOnClassesThat()
                    .resideInAnyPackage(
                            "com.fasterxml.jackson.databind..",
                            "com.fasterxml.jackson.core.."
                    )
                    .because("Jackson 3 uses tools.jackson.*; V2 runtime classes bypass the unified naming strategy and"
                            + " codecs (AGENTS \"quick self-check\")")
                    .allowEmptyShould(false);

    @ArchTest
    static final ArchRule platform_classes_must_not_use_raw_object_mapper =
            noClasses().should().dependOnClassesThat()
                    .haveFullyQualifiedName("tools.jackson.databind.ObjectMapper")
                    .because("JSON reading and writing goes through the JacksonUtils wrapper; a raw ObjectMapper loses"
                            + " the unified naming strategy and module registration (coding-java \"prohibitions\")")
                    .allowEmptyShould(false);

    private static final String LOMBOK_GENERATED = "lombok.Generated";

    @ArchTest
    static final ArchRule logger_fields_must_be_generated_by_lombok =
            fields().that().haveRawType("org.slf4j.Logger")
                    .should().beAnnotatedWith(LOMBOK_GENERATED)
                    .because("loggers come from @Slf4j; a hand-declared Logger field can pick the wrong class or name"
                            + " and drifts from lombok.config (reliability \"logging conventions\")")
                    .allowEmptyShould(false);

    private static final String LEGACY_DATE = "java.util.Date";

    @ArchTest
    static final ArchRule platform_classes_must_not_use_legacy_date_time_apis =
            noClasses().that(DescribedPredicate.not(inLayers("codec")))
                    .should().dependOnClassesThat().haveFullyQualifiedName(LEGACY_DATE)
                    .orShould().dependOnClassesThat().haveFullyQualifiedName("java.text.SimpleDateFormat")
                    .orShould().dependOnClassesThat().haveFullyQualifiedName("java.util.Calendar")
                    .because("java.time.* is immutable and thread-safe; Date / SimpleDateFormat / Calendar are mutable,"
                            + " timezone-sensitive and not thread-safe (only the codec wire layer is exempt)")
                    .allowEmptyShould(false);
}
