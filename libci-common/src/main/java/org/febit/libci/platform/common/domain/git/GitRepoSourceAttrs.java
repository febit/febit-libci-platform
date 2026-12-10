/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.git;

import org.jspecify.annotations.Nullable;

@lombok.Getter
@lombok.Setter
public class GitRepoSourceAttrs {

    @Nullable
    private Long repoId;
    @Nullable
    private Long namespaceId;
    @Nullable
    private String namespacePath;
    @Nullable
    private Long rootNamespaceId;
    @Nullable
    private String rootNamespacePath;
    @Nullable
    private Long orgId;
    @Nullable
    private String orgPath;
    @Nullable
    private String homeUrl;
}
