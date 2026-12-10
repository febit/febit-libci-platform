/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.systeminfo;

import org.febit.libci.platform.common.domain.systeminfo.SystemInfoConnectivityStatus;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoConnectivityVO;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoItemVO;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoSource;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoValueType;

import lombok.experimental.UtilityClass;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Stream;

@Slf4j
@UtilityClass
public class SystemInfoSupport {

    public static final String JAVA_CLASS_PATH_PROP = "java.class.path";
    public static final String JAR_SUFFIX = ".jar";
    private static final String MANIFEST_RESOURCE = "META-INF/MANIFEST.MF";
    private static final String ARCHIVE_BOUNDARY = "!";
    private static final String JAR_URL_PREFIX = "jar:";
    private static final String NESTED_URL_PREFIX = "nested:";
    private static final String FILE_URL_PREFIX = "file:";
    private static final long DEGRADED_LATENCY_MS = 1000L;
    private static final Pattern SENSITIVE_KEY = Pattern.compile(
            "(?i)(password|passwd|pwd|token|secret|api_?key|access_?key|private_?key"
                    + "|salt|crypt|auth|credential|cert|truststore|keystore)");
    private static final Pattern URL_USERINFO_WITH_PASSWORD =
            Pattern.compile("(?i)^([a-z0-9+.-]+://)([^/@]+):[^/@]+@");
    private static final Pattern URL_USERINFO_USER_ONLY =
            Pattern.compile("(?i)^([a-z0-9+.-]+://)([^/@]+)@");

    @FunctionalInterface
    public interface Probe {
        boolean run() throws Exception;
    }

    public static Stream<SystemInfoItemVO> toItems(
            Stream<Map.Entry<String, String>> entries, SystemInfoSource source
    ) {
        return entries
                .map(e -> isSensitiveKey(e.getKey())
                        ? SystemInfoItemVO.ofSecret(e.getKey(), source)
                        : SystemInfoItemVO.of(
                        e.getKey(),
                        maskUrl(e.getValue()),
                        SystemInfoValueType.STRING,
                        source
                ))
                .sorted(Comparator.comparing(SystemInfoItemVO::key));
    }

    /**
     * {@code startNanos} must come from {@code System.nanoTime()}; a millisecond clock reading yields garbage.
     */
    public static long elapsedMs(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000L;
    }

    public static SystemInfoConnectivityStatus okOrDegraded(long elapsedMs) {
        if (elapsedMs <= DEGRADED_LATENCY_MS) {
            return SystemInfoConnectivityStatus.OK;
        }
        log.warn("[System] Middleware probe degraded latencyMs={}", elapsedMs);
        return SystemInfoConnectivityStatus.DEGRADED;
    }

    public static SystemInfoConnectivityVO probe(String name, SystemInfoConnectivityStatus unreachable, Probe probe) {
        long start = System.nanoTime();
        try {
            boolean reachable = probe.run();
            long latencyMs = elapsedMs(start);
            return SystemInfoConnectivityVO.of(reachable ? okOrDegraded(latencyMs) : unreachable, latencyMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("[System] {} probe interrupted", name, e);
            return SystemInfoConnectivityVO.of(SystemInfoConnectivityStatus.UNREACHABLE, elapsedMs(start));
        } catch (Exception e) {
            log.warn("[System] {} probe unreachable", name, e);
            return SystemInfoConnectivityVO.of(SystemInfoConnectivityStatus.UNREACHABLE, elapsedMs(start));
        }
    }

    public static SystemInfoConnectivityVO probe(String name, Probe probe) {
        return probe(name, SystemInfoConnectivityStatus.UNREACHABLE, probe);
    }

    public static List<String> classpathEntries() {
        var entries = new LinkedHashMap<String, String>();
        for (var location : manifestArchiveLocations()) {
            entries.putIfAbsent(normalizePath(location), location);
        }
        for (var entry : classpathPropertyEntries()) {
            entries.putIfAbsent(normalizePath(entry), entry);
        }
        return List.copyOf(entries.values());
    }

    private static List<String> classpathPropertyEntries() {
        var cp = System.getProperty(JAVA_CLASS_PATH_PROP);
        if (cp == null || cp.isBlank()) {
            return List.of();
        }
        var entries = new ArrayList<String>();
        for (var entry : cp.split(Pattern.quote(File.pathSeparator))) {
            if (!entry.isBlank()) {
                entries.add(entry);
            }
        }
        return entries;
    }

    private static List<String> manifestArchiveLocations() {
        try {
            var resources = classLoader().getResources(MANIFEST_RESOURCE);
            var locations = new ArrayList<String>();
            while (resources.hasMoreElements()) {
                var location = archiveLocation(resources.nextElement().toString());
                if (location != null) {
                    locations.add(location);
                }
            }
            return locations;
        } catch (IOException e) {
            log.warn("[System] Failed to enumerate {}, dependency info incomplete", MANIFEST_RESOURCE, e);
            return List.of();
        }
    }

    private static ClassLoader classLoader() {
        var context = Thread.currentThread().getContextClassLoader();
        if (context != null) {
            return context;
        }
        var own = SystemInfoSupport.class.getClassLoader();
        return own != null ? own : ClassLoader.getSystemClassLoader();
    }

    static @Nullable String archiveLocation(String location) {
        var segments = location.split(ARCHIVE_BOUNDARY);
        if (segments.length < 2 || !segments[segments.length - 1].endsWith(MANIFEST_RESOURCE)) {
            return null;
        }
        var archive = segments[segments.length - 2];
        var path = archive.startsWith("/") ? archive.substring(1) : stripUrlPrefix(archive);
        return path.isBlank() ? null : path;
    }

    private static String stripUrlPrefix(String archive) {
        var path = archive;
        if (path.startsWith(JAR_URL_PREFIX)) {
            path = path.substring(JAR_URL_PREFIX.length());
        }
        if (path.startsWith(NESTED_URL_PREFIX)) {
            path = path.substring(NESTED_URL_PREFIX.length());
        }
        if (path.startsWith(FILE_URL_PREFIX)) {
            path = path.substring(FILE_URL_PREFIX.length());
        }
        return path;
    }

    private static String normalizePath(String entry) {
        return Path.of(entry).toAbsolutePath().normalize().toString();
    }

    public static boolean isSensitiveKey(@Nullable String key) {
        return key != null && SENSITIVE_KEY.matcher(key).find();
    }

    @Nullable
    public static String maskUrl(@Nullable String url) {
        if (url == null) {
            return null;
        }
        var withPassword = URL_USERINFO_WITH_PASSWORD.matcher(url);
        if (withPassword.find()) {
            return withPassword.replaceFirst("$1***:***@");
        }
        return URL_USERINFO_USER_ONLY.matcher(url).replaceFirst("$1***@");
    }

    private static <T> @Nullable T parseNumber(@Nullable String v, Function<String, T> parser, String typeLabel) {
        if (v == null || v.isBlank()) {
            return null;
        }
        try {
            return parser.apply(v.trim());
        } catch (NumberFormatException ignored) {
            log.trace("[System] Unparsable {}: {}", typeLabel, v);
            return null;
        }
    }

    public static @Nullable Long parseLong(@Nullable String v) {
        return parseNumber(v, Long::valueOf, "long");
    }

    public static @Nullable Integer parseInt(@Nullable String v) {
        return parseNumber(v, Integer::valueOf, "int");
    }
}
