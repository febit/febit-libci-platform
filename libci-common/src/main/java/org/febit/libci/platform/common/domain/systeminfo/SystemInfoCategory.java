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

@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface SystemInfoCategory {

    /**
     * Blank derives it from the data carrier's class name.
     */
    String key() default "";

    /**
     * Blank falls back to the key.
     */
    String title() default "";

    SystemInfoSensitivity sensitivity() default SystemInfoSensitivity.INTERNAL;
}
