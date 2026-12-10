/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.pin;

import org.jspecify.annotations.Nullable;

@lombok.Getter
@lombok.RequiredArgsConstructor
public enum PinScene {

    DASHBOARD(false),

    PROJECT_HOME(true),

    PROJECT_DASHBOARD(true),
    ;

    private static final String DASHBOARD_PREFIX = "dashboard";
    private static final String PROJECT_HOME_PREFIX = "project-home";
    private static final String PROJECTS_PREFIX = "projects";

    private final boolean projectScoped;

    public String key() {
        return key(null);
    }

    public String key(@Nullable Long projectId) {
        return switch (this) {
            case DASHBOARD -> DASHBOARD_PREFIX;
            case PROJECT_HOME -> projectId == null
                    ? PROJECT_HOME_PREFIX
                    : PROJECT_HOME_PREFIX + ":" + projectId;
            case PROJECT_DASHBOARD -> projectId == null
                    ? PROJECT_HOME_PREFIX + ":dashboard"
                    : PROJECT_HOME_PREFIX + ":" + projectId + ":dashboard";
        };
    }

    public static String dashboardProjectsKey() {
        return DASHBOARD_PREFIX + "/projects";
    }

    public static String projectGitReposKey(long projectId) {
        return PROJECTS_PREFIX + "/" + projectId + "/git-repos";
    }
}
