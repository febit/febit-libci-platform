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
import org.jspecify.annotations.Nullable;

import java.lang.management.BufferPoolMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;
import java.lang.management.MemoryUsage;
import java.lang.management.RuntimeMXBean;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

@Slf4j
@Order(SystemInfoProvider.ORDER_RUNTIME)
@Component
public class RuntimeInfoProvider implements SystemInfoProvider {

    private static final String JAVA_VERSION_PROP = "java.version";
    private static final String JAVA_VENDOR_PROP = "java.vendor";
    private static final String JAVA_HOME_PROP = "java.home";
    private static final String JVM_SYSTEM_PROPERTY_PREFIX = "-D";
    private static final String METASPACE_POOL = "Metaspace";
    private static final String CODE_CACHE_POOL = "Code Cache";

    private static JvmInfo describeJvm() {
        var rb = ManagementFactory.getRuntimeMXBean();
        var cl = ManagementFactory.getClassLoadingMXBean();
        return JvmInfo.builder()
                .javaVersion(System.getProperty(JAVA_VERSION_PROP))
                .javaVendor(System.getProperty(JAVA_VENDOR_PROP))
                .jvmName(rb.getVmName())
                .javaHome(System.getProperty(JAVA_HOME_PROP))
                .pid(pid(rb))
                .jvmArgs(filterJvmArgs(rb.getInputArguments()))
                .loadedClassCount(cl.getLoadedClassCount())
                .totalLoadedClassCount(cl.getTotalLoadedClassCount())
                .unloadedClassCount(cl.getUnloadedClassCount())
                .startTime(Instant.ofEpochMilli(rb.getStartTime()))
                .uptime(Duration.ofMillis(rb.getUptime()))
                .build();
    }

    private static MemoryInfo describeMemory() {
        var mem = ManagementFactory.getMemoryMXBean();
        var pools = ManagementFactory.getMemoryPoolMXBeans();
        var heap = mem.getHeapMemoryUsage();
        var nonHeap = mem.getNonHeapMemoryUsage();
        return MemoryInfo.builder()
                .heapUsed(heap.getUsed())
                .heapMax(heap.getMax())
                .heapCommitted(heap.getCommitted())
                .nonHeapUsed(nonHeap.getUsed())
                .nonHeapMax(nonHeap.getMax() >= 0 ? nonHeap.getMax() : null)
                .metaspaceUsed(poolUsed(pools, METASPACE_POOL))
                .metaspaceMax(poolMax(pools, METASPACE_POOL))
                .codeCacheUsed(poolUsed(pools, CODE_CACHE_POOL))
                .codeCacheMax(poolMax(pools, CODE_CACHE_POOL))
                .directBufferUsed(bufferPoolUsed("direct"))
                .mappedBufferUsed(bufferPoolUsed("mapped"))
                .build();
    }

    private static ThreadInfo describeThreads() {
        var threads = ManagementFactory.getThreadMXBean();
        long gcCount = 0;
        long gcTimeMs = -1;
        var gcNames = new ArrayList<String>();
        for (var gc : ManagementFactory.getGarbageCollectorMXBeans()) {
            gcNames.add(gc.getName());
            if (gc.getCollectionCount() >= 0) {
                gcCount += gc.getCollectionCount();
            }
            if (gc.getCollectionTime() >= 0) {
                gcTimeMs = (gcTimeMs < 0 ? 0 : gcTimeMs) + gc.getCollectionTime();
            }
        }
        int deadlocked = 0;
        try {
            long[] ids = threads.findDeadlockedThreads();
            deadlocked = ids != null ? ids.length : 0;
        } catch (Exception ignored) {
            log.trace("[System] Deadlock detection unavailable");
        }
        return ThreadInfo.builder()
                .threadCount(threads.getThreadCount())
                .peakThreadCount(threads.getPeakThreadCount())
                .totalStartedThreadCount(threads.getTotalStartedThreadCount())
                .daemonThreadCount(threads.getDaemonThreadCount())
                .deadlockedThreadCount(deadlocked)
                .gcCount(gcCount)
                .gcTime(gcTimeMs < 0 ? null : Duration.ofMillis(gcTimeMs))
                .gcCollectors(List.copyOf(gcNames))
                .build();
    }

    static @Nullable Integer pid(RuntimeMXBean rb) {
        String name = rb.getName();
        int at = name.indexOf('@');
        String p = at > 0 ? name.substring(0, at) : name;
        try {
            return Integer.valueOf(p);
        } catch (NumberFormatException ignored) {
            log.trace("[System] Unparsable JVM pid: {}", name);
            return null;
        }
    }

    private static @Nullable MemoryUsage findPoolUsage(List<MemoryPoolMXBean> pools, String nameFragment) {
        for (var pool : pools) {
            var usage = pool.getUsage();
            if (usage != null && pool.getName().contains(nameFragment)) {
                return usage;
            }
        }
        return null;
    }

    private static @Nullable Long poolUsed(List<MemoryPoolMXBean> pools, String nameFragment) {
        var usage = findPoolUsage(pools, nameFragment);
        return usage != null ? usage.getUsed() : null;
    }

    private static @Nullable Long poolMax(List<MemoryPoolMXBean> pools, String nameFragment) {
        var usage = findPoolUsage(pools, nameFragment);
        if (usage == null) {
            return null;
        }
        long max = usage.getMax();
        return max >= 0 ? max : null;
    }

    private static @Nullable Long bufferPoolUsed(String poolName) {
        for (var pool : ManagementFactory.getPlatformMXBeans(BufferPoolMXBean.class)) {
            if (poolName.equalsIgnoreCase(pool.getName())) {
                return pool.getMemoryUsed();
            }
        }
        return null;
    }

    private static boolean isSensitiveJvmArg(String arg) {
        if (!arg.startsWith(JVM_SYSTEM_PROPERTY_PREFIX)) {
            return false;
        }
        int eq = arg.indexOf('=');
        int from = JVM_SYSTEM_PROPERTY_PREFIX.length();
        String key = eq > 0 ? arg.substring(from, eq) : arg.substring(from);
        return SystemInfoSupport.isSensitiveKey(key);
    }

    static List<String> filterJvmArgs(List<String> args) {
        var kept = new ArrayList<String>();
        for (var arg : args) {
            if (!isSensitiveJvmArg(arg)) {
                kept.add(arg);
            }
        }
        return List.copyOf(kept);
    }

    @Override
    public Stream<SystemInfoCategoryVO> categories() {
        return Stream.of(
                SystemInfoCategoryVO.of(describeJvm()),
                SystemInfoCategoryVO.of(describeMemory()),
                SystemInfoCategoryVO.of(describeThreads())
        );
    }

    @SystemInfoCategory(key = "runtime-jvm", title = "JVM", sensitivity = SystemInfoSensitivity.INTERNAL)
    @lombok.Builder(
            builderClassName = "Builder"
    )
    public record JvmInfo(
            @Nullable String javaVersion,
            @Nullable String javaVendor,
            String jvmName,
            @Nullable String javaHome,
            @Nullable Integer pid,
            List<String> jvmArgs,
            int loadedClassCount,
            long totalLoadedClassCount,
            long unloadedClassCount,
            Instant startTime,
            Duration uptime
    ) implements SystemInfoData {
    }

    @SystemInfoCategory(key = "runtime-memory", title = "Memory", sensitivity = SystemInfoSensitivity.INTERNAL)
    @lombok.Builder(
            builderClassName = "Builder"
    )
    public record MemoryInfo(
            @SystemInfo(type = SystemInfoValueType.BYTES) long heapUsed,
            @SystemInfo(type = SystemInfoValueType.BYTES) long heapMax,
            @SystemInfo(type = SystemInfoValueType.BYTES) long heapCommitted,
            @SystemInfo(type = SystemInfoValueType.BYTES) long nonHeapUsed,
            @SystemInfo(type = SystemInfoValueType.BYTES) @Nullable Long nonHeapMax,
            @SystemInfo(type = SystemInfoValueType.BYTES) @Nullable Long metaspaceUsed,
            @SystemInfo(type = SystemInfoValueType.BYTES) @Nullable Long metaspaceMax,
            @SystemInfo(type = SystemInfoValueType.BYTES) @Nullable Long codeCacheUsed,
            @SystemInfo(type = SystemInfoValueType.BYTES) @Nullable Long codeCacheMax,
            @SystemInfo(type = SystemInfoValueType.BYTES) @Nullable Long directBufferUsed,
            @SystemInfo(type = SystemInfoValueType.BYTES) @Nullable Long mappedBufferUsed
    ) implements SystemInfoData {
    }

    @SystemInfoCategory(key = "runtime-threads", title = "Threads & GC", sensitivity = SystemInfoSensitivity.INTERNAL)
    @lombok.Builder(
            builderClassName = "Builder"
    )
    public record ThreadInfo(
            int threadCount,
            int peakThreadCount,
            long totalStartedThreadCount,
            int daemonThreadCount,
            int deadlockedThreadCount,
            long gcCount,
            @Nullable Duration gcTime,
            List<String> gcCollectors
    ) implements SystemInfoData {
    }
}
