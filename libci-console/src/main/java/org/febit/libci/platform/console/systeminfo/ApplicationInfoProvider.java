/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.systeminfo;

import org.springframework.boot.SpringBootVersion;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.LibciConsoleVersion;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfo;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoCategory;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoCategoryVO;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoData;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoSensitivity;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoValueType;
import org.febit.libci.platform.common.systeminfo.SystemInfoProvider;
import org.febit.libci.platform.common.systeminfo.SystemInfoSupport;
import org.febit.libci.platform.console.config.SiteProps;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.lang.management.ManagementFactory;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;

@Slf4j
@Order(SystemInfoProvider.ORDER_APPLICATION)
@Component
@lombok.RequiredArgsConstructor
public class ApplicationInfoProvider implements SystemInfoProvider {

    private static final String SERVER_PORT_PROP = "server.port";

    private final Environment env;
    private final SiteProps siteProps;

    private static @Nullable Integer intProperty(Environment env, String name) {
        return SystemInfoSupport.parseInt(env.getProperty(name));
    }

    private static @Nullable String springBootVersion() {
        try {
            return SpringBootVersion.getVersion();
        } catch (Exception e) {
            log.debug("[System] Failed to resolve spring boot version", e);
            return null;
        }
    }

    @Override
    public Stream<SystemInfoCategoryVO> categories() {
        return Stream.of(SystemInfoCategoryVO.of(describe()));
    }

    private ApplicationInfo describe() {
        var rb = ManagementFactory.getRuntimeMXBean();
        return ApplicationInfo.builder()
                .group(LibciConsoleVersion.groupId())
                .artifact(LibciConsoleVersion.artifactId())
                .version(LibciConsoleVersion.version())
                .buildTime(LibciConsoleVersion.buildTime())
                .gitCommit(LibciConsoleVersion.commitId())
                .springBootVersion(springBootVersion())
                .activeProfiles(List.of(env.getActiveProfiles()))
                .serverPort(intProperty(env, SERVER_PORT_PROP))
                .apiBaseUrl(siteProps.apiBaseUrl())
                .startTime(Instant.ofEpochMilli(rb.getStartTime()))
                .uptime(Duration.ofMillis(rb.getUptime()))
                .build();
    }

    @SystemInfoCategory(key = "application", title = "Application", sensitivity = SystemInfoSensitivity.PUBLIC)
    @lombok.Builder(
            builderClassName = "Builder"
    )
    public record ApplicationInfo(
            String group,
            String artifact,
            String version,
            @Nullable Instant buildTime,
            String gitCommit,
            @Nullable String springBootVersion,
            List<String> activeProfiles,
            @Nullable Integer serverPort,
            @SystemInfo(type = SystemInfoValueType.URL) String apiBaseUrl,
            Instant startTime,
            Duration uptime
    ) implements SystemInfoData {
    }
}
