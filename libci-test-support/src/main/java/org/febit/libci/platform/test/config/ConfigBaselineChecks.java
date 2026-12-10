/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.test.config;

import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

public final class ConfigBaselineChecks {

    private static final String IMPORT_KEY = "spring.config.import";
    private static final String CLASSPATH_PREFIX = "classpath:";
    private static final Pattern INDEXED_KEY = Pattern.compile("(.+?)\\[(\\d+)]$");
    private static final Set<String> IDENTITY_KEYS = Set.of(
            "spring.profiles.active",
            "spring.application.name",
            "server.port"
    );

    private ConfigBaselineChecks() {
    }

    public static List<String> imports(String manifest) {
        var value = properties(manifest).get(IMPORT_KEY);
        assertThat(value).as("%s must declare %s", manifest, IMPORT_KEY).isInstanceOf(List.class);
        return ((List<?>) value).stream()
                .map(String::valueOf)
                .map(location -> location.startsWith(CLASSPATH_PREFIX)
                        ? location.substring(CLASSPATH_PREFIX.length()) : location)
                .toList();
    }

    public static void assertManifest(String manifest, List<String> expectedImports) {
        assertThat(imports(manifest))
                .as("%s import order decides precedence: shared baseline first, this service last", manifest)
                .isEqualTo(expectedImports);
        expectedImports.forEach(resource -> assertThat(new ClassPathResource(resource).exists())
                .as("imported resource must be on the classpath: %s", resource)
                .isTrue());
    }

    public static void assertIdentityOnly(String manifest) {
        var keys = new LinkedHashSet<>(properties(manifest).keySet());
        keys.remove(IMPORT_KEY);
        assertThat(keys)
                .as("%s may only carry identity: imported baselines override it, so business keys there lose", manifest)
                .isEqualTo(IDENTITY_KEYS);
    }

    public static void assertPeersDisjoint(List<String> resources) {
        for (int i = 1; i < resources.size(); i++) {
            for (int j = i + 1; j < resources.size(); j++) {
                var shared = new LinkedHashSet<>(properties(resources.get(i)).keySet());
                shared.retainAll(properties(resources.get(j)).keySet());
                assertThat(shared)
                        .as("%s and %s are peers, so the later import silently shadows these keys: %s",
                                resources.get(i), resources.get(j), shared)
                        .isEmpty();
            }
        }
    }

    public static Object value(List<String> resources, String key) {
        Object found = null;
        for (var resource : resources) {
            var candidate = properties(resource).get(key);
            if (candidate != null) {
                found = candidate;
            }
        }
        return found;
    }

    private static Map<String, Object> properties(String resource) {
        var classPathResource = new ClassPathResource(resource);
        assertThat(classPathResource.exists()).as("config resource on the classpath: %s", resource).isTrue();
        var merged = new LinkedHashMap<String, Object>();
        var indexed = new LinkedHashMap<String, TreeMap<Integer, Object>>();
        try {
            for (var propertySource : new YamlPropertySourceLoader().load(resource, classPathResource)) {
                if (!(propertySource.getSource() instanceof Map<?, ?> source)) {
                    continue;
                }
                source.forEach((rawKey, rawValue) -> {
                    var key = String.valueOf(rawKey);
                    var matcher = INDEXED_KEY.matcher(key);
                    if (matcher.matches()) {
                        indexed.computeIfAbsent(matcher.group(1), k -> new TreeMap<>())
                                .put(Integer.valueOf(matcher.group(2)), normalize(rawValue));
                        return;
                    }
                    merged.put(key, normalize(rawValue));
                });
            }
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        indexed.forEach((key, values) -> merged.put(key, List.copyOf(values.values())));
        return merged;
    }

    private static Object normalize(Object value) {
        if (value instanceof CharSequence text) {
            return text.toString();
        }
        if (value instanceof List<?> list) {
            return list.stream().map(ConfigBaselineChecks::normalize).toList();
        }
        return value;
    }
}
