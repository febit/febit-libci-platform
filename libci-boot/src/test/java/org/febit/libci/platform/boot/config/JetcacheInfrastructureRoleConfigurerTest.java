/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.beans.factory.support.RootBeanDefinition;

import static org.junit.jupiter.api.Assertions.assertEquals;

class JetcacheInfrastructureRoleConfigurerTest {

    @Test
    void marksJetcacheConfigBeansAsInfrastructure() {
        var factory = new DefaultListableBeanFactory();
        for (var name : JetcacheInfrastructureRoleConfigurer.JETCACHE_CONFIG_CLASSES) {
            factory.registerBeanDefinition(name, new RootBeanDefinition(name));
            factory.registerBeanDefinition(name + "$$SpringCGLIB$$0", new RootBeanDefinition(name + "$$SpringCGLIB$$0"));
        }

        new JetcacheInfrastructureRoleConfigurer().postProcessBeanFactory(factory);

        for (var name : JetcacheInfrastructureRoleConfigurer.JETCACHE_CONFIG_CLASSES) {
            assertEquals(BeanDefinition.ROLE_INFRASTRUCTURE,
                    factory.getBeanDefinition(name + "$$SpringCGLIB$$0").getRole(), name + " cglib");
            assertEquals(BeanDefinition.ROLE_INFRASTRUCTURE,
                    factory.getBeanDefinition(name).getRole(), name);
        }
    }
}
