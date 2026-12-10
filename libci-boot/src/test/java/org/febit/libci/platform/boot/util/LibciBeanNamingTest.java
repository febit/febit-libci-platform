/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.util;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.RootBeanDefinition;
import org.tabletest.junit.TableTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class LibciBeanNamingTest {

    private final LibciBeanNaming naming = new LibciBeanNaming();

    private String beanNameOf(String className) {
        var definition = new RootBeanDefinition();
        definition.setBeanClassName(className);
        return naming.buildDefaultBeanName(definition);
    }

    @TableTest("""
            Scenario              | className                                            | expectBeanName
            febit boot prefix     | org.febit.boot.auth.ActorResolver                    | febit.auth.ActorResolver
            platform prefix       | org.febit.libci.platform.console.api.GitRepoApi      | libci.console.api.GitRepoApi
            foreign package kept  | com.acme.Widget                                      | com.acme.Widget
            default package kept  | Widget                                               | Widget
            """)
    void buildDefaultBeanName(String className, String expectBeanName) {
        assertThat(beanNameOf(className))
                .as("class=%s", className)
                .isEqualTo(expectBeanName);
    }

    @Test
    void buildDefaultBeanName_rejectsDefinitionWithoutClass() {
        var definition = new RootBeanDefinition();

        var ex = assertThrows(IllegalStateException.class, () -> naming.buildDefaultBeanName(definition));

        assertThat(ex).hasMessageContaining("No bean class name set");
    }
}
