/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.ANNOTATION_TYPE;
import static java.lang.annotation.ElementType.CONSTRUCTOR;
import static java.lang.annotation.ElementType.FIELD;
import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.ElementType.PARAMETER;
import static java.lang.annotation.ElementType.TYPE_USE;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

/**
 * A branch or tag ref, short ({@code main}, {@code v1.2.3}) or qualified ({@code refs/heads/main},
 * {@code refs/tags/v1.2.3}). A commit id is not a ref: git reads it as a destination guess and fetches
 * into {@code refs/heads/<sha>}.
 */
@Documented
@Retention(RUNTIME)
@Constraint(validatedBy = {GitRefValidator.class})
@Target({METHOD, FIELD, ANNOTATION_TYPE, CONSTRUCTOR, PARAMETER, TYPE_USE})
public @interface GitRef {

    @Target({METHOD, FIELD, ANNOTATION_TYPE, CONSTRUCTOR, PARAMETER, TYPE_USE})
    @Retention(RUNTIME)
    @Documented
    @interface List {

        GitRef[] value();
    }

    String message() default "Invalid git ref";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
