/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.config;

import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.ClassUtils;

import java.util.Set;

@Component
public class JetcacheInfrastructureRoleConfigurer implements BeanFactoryPostProcessor {

    static final Set<String> JETCACHE_CONFIG_CLASSES = Set.of(
            "com.alicp.jetcache.anno.config.JetCacheProxyConfiguration",
            "com.alicp.jetcache.anno.config.CommonConfiguration"
    );

    private static String userClassOf(String className) {
        var separator = className.indexOf(ClassUtils.CGLIB_CLASS_SEPARATOR);
        return separator < 0 ? className : className.substring(0, separator);
    }

    @Override
    public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) throws BeansException {
        for (String name : beanFactory.getBeanDefinitionNames()) {
            var definition = beanFactory.getBeanDefinition(name);
            var className = definition.getBeanClassName();
            if (className == null) {
                continue;
            }
            if (JETCACHE_CONFIG_CLASSES.contains(userClassOf(className))) {
                definition.setRole(BeanDefinition.ROLE_INFRASTRUCTURE);
            }
        }
    }
}
