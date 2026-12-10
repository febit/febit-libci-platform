/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.api;

import org.junit.jupiter.api.Test;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;

import org.febit.libci.platform.common.auth.Permissions;

import java.io.File;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Spliterator;
import java.util.Spliterators;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

import static org.assertj.core.api.Assertions.assertThat;

class ApiPermissionsTest {

    @Test
    void everyEndpointRequiresInternalPermission() throws Exception {
        var pkg = ApiPermissionsTest.class.getPackageName();
        var resources = Thread.currentThread().getContextClassLoader().getResources(pkg.replace('.', '/'));
        var classes = StreamSupport.stream(
                        Spliterators.spliteratorUnknownSize(resources.asIterator(), Spliterator.ORDERED),
                        false)
                .flatMap(url -> {
                    if (!"file".equals(url.getProtocol())) {
                        return Stream.<String>empty();
                    }
                    try {
                        var root = Path.of(url.toURI());
                        return Files.walk(root)
                                .filter(p -> p.toString().endsWith(".class"))
                                .map(p -> pkg + "." + root.relativize(p).toString()
                                        .replace(File.separatorChar, '.')
                                        .replace(".class", ""));
                    } catch (Exception e) {
                        throw new IllegalStateException(e);
                    }
                })
                .map(name -> {
                    try {
                        return Class.forName(name);
                    } catch (ClassNotFoundException e) {
                        throw new IllegalStateException(e);
                    }
                })
                .filter(clazz -> AnnotatedElementUtils.hasAnnotation(clazz, Controller.class))
                .toList();

        assertThat(classes).isNotEmpty();
        for (var clazz : classes) {
            for (Method method : clazz.getDeclaredMethods()) {
                if (AnnotatedElementUtils.findMergedAnnotation(method, RequestMapping.class) == null) {
                    continue;
                }
                assertThat(method.getAnnotation(Permissions.Internal.class))
                        .as("%s#%s must be @Permissions.Internal", clazz.getSimpleName(), method.getName())
                        .isNotNull();
            }
        }
    }
}
