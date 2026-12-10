/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.git;

import org.febit.libci.platform.common.git.RefMatcher;

import io.swagger.v3.oas.annotations.media.Schema;

@lombok.Getter
@lombok.Setter
public class GitWebhookPreviewVO {

    private RefMatcher.Classification result;
    @Schema(description = "Set instead of failing the call when a rule's regex is invalid")
    private boolean invalidRegex;
}
