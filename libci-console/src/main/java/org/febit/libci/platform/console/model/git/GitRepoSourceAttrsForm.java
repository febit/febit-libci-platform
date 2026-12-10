/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.git;

import org.febit.libci.platform.common.validation.EcmaSafeId;

import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

@lombok.Getter
@lombok.Setter
public class GitRepoSourceAttrsForm {

    @Nullable
    @EcmaSafeId
    private Long repoId;

    @Nullable
    @EcmaSafeId
    private Long namespaceId;
    @Nullable
    @Size(max = 240)
    private String namespacePath;

    @Nullable
    @EcmaSafeId
    private Long rootNamespaceId;
    @Nullable
    @Size(max = 240)
    private String rootNamespacePath;

    @Nullable
    @EcmaSafeId
    private Long orgId;
    @Nullable
    @Size(max = 240)
    private String orgPath;

    @Nullable
    @Size(max = 240)
    private String homeUrl;
}
