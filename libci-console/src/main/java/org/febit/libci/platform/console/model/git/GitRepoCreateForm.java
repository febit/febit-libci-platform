/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.git;

import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.validation.FieldLimits;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;


@lombok.Getter
@lombok.Setter
public class GitRepoCreateForm {

    @NotNull
    @EcmaSafeId
    private Long instanceId;
    @Nullable
    @Size(max = FieldLimits.MAX_NAME_LENGTH)
    private String name;
    @NotBlank
    @Size(max = FieldLimits.MAX_SLUG_LENGTH)
    private String path;
    @Nullable
    @Size(max = FieldLimits.MAX_GIT_URL_LENGTH)
    private String urlSsh;
    @Nullable
    @Size(max = FieldLimits.MAX_GIT_URL_LENGTH)
    private String urlHttp;
    @Nullable
    @Size(max = FieldLimits.MAX_GIT_URL_LENGTH)
    private String urlHttps;
    @Nullable
    @Size(max = FieldLimits.MAX_CMDB_UID_LENGTH)
    private String cmdbUid;
    @Nullable
    @Size(max = FieldLimits.MAX_DESC_LENGTH)
    private String description;

    @Nullable
    @Valid
    private GitRepoSourceAttrsForm sourceAttrs;

    @Nullable
    @Valid
    private GitRepoSshKeyCredentialInput sshKeyCredential;
    @Nullable
    @Valid
    private GitRepoPasswordCredentialInput passwordCredential;
}
