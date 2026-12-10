/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.gitea.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;


@lombok.Getter
@lombok.Setter
public class GiteaWebhookTargetForm {

    private Long gitInstanceId;

    @NotBlank
    @Size(max = 255)
    private String owner;

    @NotBlank
    @Size(max = 255)
    private String repo;

    public String repoPath() {
        return owner + "/" + repo;
    }
}
