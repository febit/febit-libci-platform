/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.systeminfo;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.domain.systeminfo.SystemInfoCategory;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoCategoryVO;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoData;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoSensitivity;
import org.febit.libci.platform.common.systeminfo.SystemInfoProvider;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.lang.management.ManagementFactory;
import java.net.InetAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.TimeZone;
import java.util.stream.Stream;

@Slf4j
@Order(SystemInfoProvider.ORDER_RUNTIME)
@Component
public class OsInfoProvider implements SystemInfoProvider {

    private static final String KUBERNETES_SERVICE_HOST_ENV = "KUBERNETES_SERVICE_HOST";
    private static final String DOCKERENV_PATH = "/.dockerenv";

    private static OsSystemInfo describeSystem() {
        var os = ManagementFactory.getOperatingSystemMXBean();
        return OsSystemInfo.builder()
                .osName(os.getName())
                .osVersion(os.getVersion())
                .osArch(os.getArch())
                .hostName(safeHostName())
                .containerized(detectContainer())
                .fileEncoding(System.getProperty("file.encoding"))
                .userTimezone(TimeZone.getDefault().getID())
                .userCountry(System.getProperty("user.country"))
                .build();
    }

    private static @Nullable String safeHostName() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (Exception ignored) {
            log.trace("[System] Failed to resolve host name");
            return null;
        }
    }

    private static boolean detectContainer() {
        if (System.getenv(KUBERNETES_SERVICE_HOST_ENV) != null) {
            return true;
        }
        try {
            if (Files.exists(Path.of(DOCKERENV_PATH))) {
                return true;
            }
        } catch (Exception ignored) {
            log.trace("[System] Container detection failed");
        }
        return false;
    }

    @Override
    public Stream<SystemInfoCategoryVO> categories() {
        return Stream.of(SystemInfoCategoryVO.of(describeSystem()));
    }

    @SystemInfoCategory(key = "os-system", title = "System", sensitivity = SystemInfoSensitivity.INTERNAL)
    @lombok.Builder(
            builderClassName = "Builder"
    )
    public record OsSystemInfo(
            String osName,
            String osVersion,
            String osArch,
            @Nullable String hostName,
            boolean containerized,
            @Nullable String fileEncoding,
            String userTimezone,
            @Nullable String userCountry
    ) implements SystemInfoData {
    }
}
