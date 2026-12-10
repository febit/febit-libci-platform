/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.auth;

import org.febit.boot.permission.Permission;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

public @interface Permissions {

    String MODULE = "libci";
    String ANY = "any";

    String ADMIN = "admin";
    String MAINTENANCE = "maintenance";
    String BASIC = "basic";

    String RUNNER = "runner";
    String RUNNER_JOB = "runner-job";
    String INTERNAL = "internal";
    String GIT_WEBHOOK = "git-webhook";

    @Permission(module = MODULE, resource = ANY, action = RUNNER)
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    @interface Runner {
    }

    /**
     * Job-level endpoints: reached by the {@code RUNNER_JOB} subject only, never by a runner token.
     */
    @Permission(module = MODULE, resource = ANY, action = RUNNER_JOB)
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    @interface RunnerJob {
    }

    @Permission(module = MODULE, resource = ANY, action = INTERNAL)
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    @interface Internal {
    }

    @Permission(module = MODULE, resource = ANY, action = GIT_WEBHOOK)
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    @interface GitWebhook {
    }

    @Permission(module = MODULE, resource = ANY, action = ADMIN)
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    @interface Admin {
    }

    @Permission(module = MODULE, resource = ANY, action = MAINTENANCE)
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    @interface Maintenance {
    }

    @Permission(module = MODULE, resource = ANY, action = BASIC)
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    @interface BasicUser {
    }
}
