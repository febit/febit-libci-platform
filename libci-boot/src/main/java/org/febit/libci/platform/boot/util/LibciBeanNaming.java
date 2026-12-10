/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.util;

import org.apache.commons.lang3.Strings;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.AnnotationBeanNameGenerator;
import org.springframework.util.Assert;

public class LibciBeanNaming extends AnnotationBeanNameGenerator {

    private static final String FEBIT_BOOT_PKG = "org.febit.boot.";
    private static final String FEBIT = "febit.";

    private static final String LIBCI_PLATFORM_PKG = "org.febit.libci.platform.";
    private static final String LIBCI = "libci.";

    @Override
    protected String buildDefaultBeanName(BeanDefinition definition) {
        var beanClassName = definition.getBeanClassName();
        Assert.state(beanClassName != null, "No bean class name set");
        if (beanClassName.startsWith(FEBIT_BOOT_PKG)) {
            return FEBIT + Strings.CS.removeStart(beanClassName, FEBIT_BOOT_PKG);
        }
        if (beanClassName.startsWith(LIBCI_PLATFORM_PKG)) {
            return LIBCI + Strings.CS.removeStart(beanClassName, LIBCI_PLATFORM_PKG);
        }
        return beanClassName;
    }
}
