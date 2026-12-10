/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime.trace;

import org.febit.libci.platform.console.util.ConsoleErrors;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.file.ClosedWatchServiceException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.WatchEvent;
import java.nio.file.WatchService;
import java.util.function.Consumer;

import static java.nio.file.StandardWatchEventKinds.ENTRY_CREATE;
import static java.nio.file.StandardWatchEventKinds.ENTRY_MODIFY;

@Slf4j
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class JobTraceWatcher {

    private final Path rootDir;
    private final Consumer<Path> sink;

    private volatile boolean running;

    @Nullable
    private volatile Thread watchThread = null;

    private static void watch(WatchService service, Path dir) {
        try {
            dir.register(service, ENTRY_CREATE, ENTRY_MODIFY);
        } catch (IOException e) {
            log.warn("[Trace] Failed to register watch on trace dir; relying on periodic slice tick: {}", dir, e);
        }
    }

    public void start() {
        var service = openWatcher();
        running = true;
        watchThread = Thread.ofVirtual()
                .name("job-trace-watcher")
                .start(() -> watchLoop(service));
        log.info("[Trace] JobTraceWatcher started: rootDir={}", rootDir);
    }

    public void stop() {
        running = false;
        var thread = watchThread;
        watchThread = null;
        if (thread != null) {
            thread.interrupt();
        }
    }

    private WatchService openWatcher() {
        try {
            Files.createDirectories(rootDir);
            var service = FileSystems.getDefault().newWatchService();
            rootDir.register(service, ENTRY_CREATE);
            try (var dirs = Files.list(rootDir)) {
                dirs.filter(Files::isDirectory)
                        .forEach(dir -> watch(service, dir));
            }
            return service;
        } catch (IOException e) {
            log.error("[Trace] Failed to open trace watcher: {}", rootDir, e);
            throw ConsoleErrors.CONSOLE_INTERNAL.exception("Failed to open job trace watcher: {0}", rootDir);
        }
    }

    private void watchLoop(WatchService service) {
        while (running) {
            try {
                var key = service.take();
                var dir = (Path) key.watchable();
                for (var event : key.pollEvents()) {
                    dispatch(service, dir, event);
                }
                key.reset();
            } catch (InterruptedException _) {
                Thread.currentThread().interrupt();
                break;
            } catch (ClosedWatchServiceException _) {
                break;
            }
        }
        try {
            service.close();
        } catch (IOException e) {
            log.debug("[Trace] Failed to close WatchService", e);
        }
    }

    private void dispatch(WatchService service, Path dir, WatchEvent<?> event) {
        if (!(event.context() instanceof Path relative)) {
            return;
        }
        var target = dir.resolve(relative);
        if (dir.equals(rootDir) && event.kind() == ENTRY_CREATE && Files.isDirectory(target)) {
            watch(service, target);
            return;
        }
        try {
            sink.accept(target);
        } catch (RuntimeException e) {
            log.warn("[Trace] Trace change sink failed for {}", target, e);
        }
    }
}
