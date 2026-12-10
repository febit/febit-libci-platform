/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.overview;

@lombok.Getter
@lombok.Setter
@lombok.Builder(
        builderClassName = "Builder"
)
public class AdminOverviewCountsVO {

    private long projectSpaces;
    private long projects;
    private long gitRepos;
    private long pipelines;
    private long jobs;
    private long accounts;
    private long gitInstances;
    private long runners;
    private long systemCiVariables;
    private long holdoutPipelines;
}
