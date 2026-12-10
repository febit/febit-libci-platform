/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.archguard;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public enum PlatformModule {

    COMMON(Set.of(), "common", "domain", "jmodel"),
    TEST_SUPPORT(Set.of(COMMON), "test"),
    BOOT(Set.of(COMMON), "boot"),
    CLIENTS(Set.of(COMMON), "clients"),
    WORKFLOW_CONTRACT(Set.of(COMMON), "workflow.contract"),
    WORKFLOW_CLIENT(Set.of(COMMON, WORKFLOW_CONTRACT), "workflow.client"),
    WORKFLOW(Set.of(COMMON, WORKFLOW_CONTRACT, BOOT), "workflow"),
    CONSOLE(Set.of(COMMON, WORKFLOW_CONTRACT, WORKFLOW_CLIENT, BOOT, CLIENTS), "console"),
    WEBHOOK(Set.of(COMMON, WORKFLOW_CONTRACT, WORKFLOW_CLIENT), "webhook"),
    RUNNER_COORDINATOR(Set.of(COMMON, WORKFLOW_CONTRACT, WORKFLOW_CLIENT), "runner.coordinator"),
    INTEGRATION(Set.of(COMMON, BOOT, WEBHOOK, RUNNER_COORDINATOR), "integration"),
    ;

    public static final String BASE_PACKAGE = "org.febit.libci.platform";

    private static final List<PackageRoot> PACKAGE_ROOTS = packageRoots();

    private final Set<PlatformModule> dependsOn;
    private final List<String> roots;

    PlatformModule(Set<PlatformModule> dependsOn, String... roots) {
        this.dependsOn = dependsOn;
        this.roots = List.of(roots);
    }

    public static Optional<PlatformModule> resolve(String className) {
        return PACKAGE_ROOTS.stream()
                .filter(root -> className.startsWith(root.prefix() + "."))
                .findFirst()
                .map(PackageRoot::module);
    }

    public static boolean inLayer(String className, String layer) {
        if (!className.startsWith(BASE_PACKAGE + ".")) {
            return false;
        }
        var packageName = className.substring(0, className.lastIndexOf('.') + 1);
        return packageName.contains("." + layer + ".") || packageName.endsWith("." + layer + ".");
    }

    private static List<PackageRoot> packageRoots() {
        return Arrays.stream(values())
                .flatMap(module -> module.roots.stream()
                        .map(root -> new PackageRoot(BASE_PACKAGE + "." + root, module)))
                .sorted(Comparator.comparingInt((PackageRoot root) -> root.prefix().length()).reversed())
                .toList();
    }

    public boolean allows(PlatformModule target) {
        return target == this || dependsOn.contains(target);
    }

    private record PackageRoot(String prefix, PlatformModule module) {
    }
}
