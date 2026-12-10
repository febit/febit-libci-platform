/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.systeminfo;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.domain.systeminfo.SystemInfo;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoCategory;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoCategoryVO;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoData;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoSensitivity;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoValueType;
import org.febit.libci.platform.common.systeminfo.SystemInfoProvider;
import org.febit.libci.platform.common.systeminfo.SystemInfoSupport;

import lombok.extern.slf4j.Slf4j;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

@Slf4j
@Order(SystemInfoProvider.ORDER_PLATFORM)
@Component
public class ClasspathInfoProvider implements SystemInfoProvider {

    @Override
    public Stream<SystemInfoCategoryVO> categories() {
        var entries = SystemInfoSupport.classpathEntries();
        long jarCount = 0;
        long dirCount = 0;
        long jarBytes = 0;
        for (var entry : entries) {
            try {
                var path = Path.of(entry);
                if (entry.endsWith(SystemInfoSupport.JAR_SUFFIX)) {
                    jarCount++;
                    jarBytes += Files.size(path);
                } else if (Files.isDirectory(path)) {
                    dirCount++;
                }
            } catch (Exception ignored) {
                log.trace("[System] Unreadable classpath entry: {}", entry);
            }
        }
        var info = ClasspathInfo.builder()
                .jarCount(jarCount)
                .dirCount(dirCount)
                .jarTotalSize(jarBytes)
                .classpath(entries)
                .build();
        return Stream.of(SystemInfoCategoryVO.of(info));
    }

    @SystemInfoCategory(key = "classpath", title = "Classpath", sensitivity = SystemInfoSensitivity.INTERNAL)
    @lombok.Builder(
            builderClassName = "Builder"
    )
    public record ClasspathInfo(
            long jarCount,
            long dirCount,
            @SystemInfo(type = SystemInfoValueType.BYTES) long jarTotalSize,
            List<String> classpath
    ) implements SystemInfoData {
    }
}
