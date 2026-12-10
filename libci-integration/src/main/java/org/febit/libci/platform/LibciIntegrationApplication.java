/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform;

import com.alicp.jetcache.anno.config.EnableMethodCache;
import org.febit.boot.EnableFebitAuth;
import org.febit.boot.FebitBoot;
import org.febit.boot.module.FebitModuleEnvironments;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.ComponentScan;

import org.febit.libci.platform.boot.util.LibciBeanNaming;

@EnableFebitAuth
@SpringBootApplication
@ComponentScan(
        nameGenerator = LibciBeanNaming.class
)
@ConfigurationPropertiesScan(basePackageClasses = {
        org.febit.libci.platform.boot.config.Anchor.class,
        org.febit.libci.platform.webhook.config.Anchor.class,
        org.febit.libci.platform.runner.coordinator.config.Anchor.class,
})
@EnableMethodCache(basePackages = "org.febit.libci.platform")
@FebitModuleEnvironments(value = LibciIntegrationVersion.class)
@FebitModuleEnvironments(value = FebitBoot.class, prefix = "febit-boot")
public class LibciIntegrationApplication {

    static void main(String[] args) {
        new SpringApplicationBuilder(LibciIntegrationApplication.class)
                .run(args);
    }
}
