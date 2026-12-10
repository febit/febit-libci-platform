/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.systeminfo;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target({ElementType.RECORD_COMPONENT, ElementType.FIELD, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface SystemInfo {

    /**
     * Item key; blank derives it from the property name.
     */
    String key() default "";

    /**
     * Value type; AUTO derives it from the Java type. Specify only to refine.
     */
    SystemInfoValueType type() default SystemInfoValueType.AUTO;
}
