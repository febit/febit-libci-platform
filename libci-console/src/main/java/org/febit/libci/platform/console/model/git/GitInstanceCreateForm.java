/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.git;

import org.febit.libci.platform.common.domain.git.GitInstanceBaseUrls;
import org.febit.libci.platform.common.domain.git.GitInstanceKind;
import org.febit.libci.platform.common.validation.FieldLimits;
import org.febit.libci.platform.common.validation.Slug;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

@Schema(description = "Quick link credentials and bot config are required when quickLinkEnabled is true.")
@lombok.Getter
@lombok.Setter
public class GitInstanceCreateForm {

    @NotBlank
    @Slug
    private String slug;

    @NotBlank
    @Size(max = FieldLimits.MAX_NAME_LENGTH)
    private String name;

    @NotNull
    private Boolean enabled;

    @NotNull
    private GitInstanceKind kind;

    @Nullable
    @Size(max = FieldLimits.MAX_DESC_LENGTH)
    private String description;

    @Valid
    @Nullable
    private GitInstanceBaseUrls baseUrls;

    @Nullable
    @Size(max = FieldLimits.MAX_CMDB_UID_LENGTH)
    private String cmdbUid;

    @Nullable
    private Boolean quickLinkEnabled;

    @Valid
    @Nullable
    private GitInstanceAdminCreateInput adminCredential;

    @Valid
    @Nullable
    private GitInstanceOauthInput oauthCredential;

    @Valid
    @Nullable
    private GitInstanceQuickLinkConfigInput quickLinkConfig;
}
