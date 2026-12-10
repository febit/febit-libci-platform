/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.config;

import lombok.experimental.UtilityClass;

import java.util.List;

@UtilityClass
public class GitlabAuthHeaders {

    public static final String PRIVATE_TOKEN = "PRIVATE-TOKEN";
    public static final String JOB_TOKEN = "JOB-TOKEN";
    public static final String RUNNER_TOKEN = "RUNNER-TOKEN";
    public static final String WEBHOOK_TOKEN = "X-Gitlab-Token";

    public static final List<String> TOKENS = List.of(PRIVATE_TOKEN, JOB_TOKEN, RUNNER_TOKEN, WEBHOOK_TOKEN);
}
