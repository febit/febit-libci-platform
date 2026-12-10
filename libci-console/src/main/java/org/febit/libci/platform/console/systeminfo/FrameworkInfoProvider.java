/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.systeminfo;

import org.apache.commons.io.FilenameUtils;
import org.apache.commons.lang3.Strings;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.domain.systeminfo.SystemInfoCategoryVO;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoItemVO;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoSource;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoValueType;
import org.febit.libci.platform.common.systeminfo.SystemInfoProvider;
import org.febit.libci.platform.common.systeminfo.SystemInfoSupport;
import org.febit.libci.platform.common.util.Texts;

import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

@Slf4j
@Order(SystemInfoProvider.ORDER_PLATFORM)
@Component
public class FrameworkInfoProvider implements SystemInfoProvider {

    private static final String FEBIT_PREFIX = "febit-";
    private static final char VERSION_SEPARATOR = '-';
    private static final Set<String> CORE_DEPENDENCIES = Set.of(
            "jetcache-core", "jetcd-core", "org.eclipse.jgit", "flyway-core",
            "amqp-client", "postgresql", "HikariCP", "micrometer-registry-prometheus",
            "spring-core", "spring-security-core", "spring-web", "spring-jdbc", "spring-tx", "spring-context",
            "jackson-databind", "jackson-core", "slf4j-api", "logback-classic", "logback-core",
            "micrometer-core", "jsqlparser", "commons-lang3", "snakeyaml", "tomcat-embed-core", "guava"
    );
    private static final List<StaticVersionProbe> VERSION_PROBES = List.of(
            new StaticVersionProbe("springFramework", "org.springframework.core.SpringVersion", "getVersion"),
            new StaticVersionProbe("springBoot", "org.springframework.boot.SpringBootVersion", "getVersion"),
            new StaticVersionProbe("jooq", "org.jooq.Constants", "VERSION"),
            new StaticVersionProbe("jetty", "org.eclipse.jetty.util.Jetty", "VERSION"),
            new StaticVersionProbe("netty", "io.netty.util.Version", "identify")
    );

    private static void tryStaticVersion(List<SystemInfoItemVO> items, StaticVersionProbe probe) {
        try {
            Class<?> c = Class.forName(probe.className());
            String v = null;
            try {
                var m = c.getMethod(probe.member());
                Object r = m.invoke(null);
                if (r != null) {
                    v = r.toString();
                }
            } catch (NoSuchMethodException ignored) {
                log.trace("[System] {}#{} has no accessor, reading as field", probe.className(), probe.member());
                var f = c.getField(probe.member());
                Object r = f.get(null);
                if (r != null) {
                    v = r.toString();
                }
            }
            if (v != null) {
                items.add(SystemInfoItemVO.of(
                        probe.label(),
                        Texts.firstLine(v),
                        SystemInfoValueType.STRING,
                        SystemInfoSource.COMPUTED
                ));
            }
        } catch (ClassNotFoundException ignored) {
            log.trace("[System] Probe class {} unavailable", probe.className());
        } catch (Exception e) {
            log.debug("[System] Failed to resolve static version", e);
        }
    }

    static int firstVersionSeparator(String name) {
        for (int i = 1; i < name.length() - 1; i++) {
            if (name.charAt(i) == VERSION_SEPARATOR && Character.isDigit(name.charAt(i + 1))) {
                return i;
            }
        }
        return -1;
    }

    @Override
    public Stream<SystemInfoCategoryVO> categories() {
        var coreItems = new ArrayList<SystemInfoItemVO>();
        for (var probe : VERSION_PROBES) {
            tryStaticVersion(coreItems, probe);
        }

        var depItems = new ArrayList<SystemInfoItemVO>();
        var febitItems = new ArrayList<SystemInfoItemVO>();
        var emitted = new HashSet<String>();
        for (var entry : SystemInfoSupport.classpathEntries()) {
            String fileName = FilenameUtils.getName(entry);
            if (!fileName.endsWith(SystemInfoSupport.JAR_SUFFIX)) {
                continue;
            }
            String bare = Strings.CS.removeEnd(fileName, SystemInfoSupport.JAR_SUFFIX);
            int at = firstVersionSeparator(bare);
            if (at <= 0) {
                continue;
            }
            String name = bare.substring(0, at);
            if (!emitted.add(name)) {
                continue;
            }
            String version = bare.substring(at + 1);
            var item = SystemInfoItemVO.of(
                    name,
                    version,
                    SystemInfoValueType.STRING,
                    SystemInfoSource.CLASSPATH
            );
            if (CORE_DEPENDENCIES.contains(name)) {
                depItems.add(item);
            } else if (name.startsWith(FEBIT_PREFIX)) {
                febitItems.add(item);
            }
        }

        coreItems.sort(Comparator.comparing(SystemInfoItemVO::key));
        depItems.sort(Comparator.comparing(SystemInfoItemVO::key));
        febitItems.sort(Comparator.comparing(SystemInfoItemVO::key));
        return Stream.of(
                SystemInfoCategoryVO.ofInternal("framework-core", "Framework", coreItems),
                SystemInfoCategoryVO.ofInternal("framework-deps", "Dependencies", depItems),
                SystemInfoCategoryVO.ofInternal("framework-febit", "Febit Libs", febitItems)
        );
    }

    private record StaticVersionProbe(String label, String className, String member) {
    }
}
