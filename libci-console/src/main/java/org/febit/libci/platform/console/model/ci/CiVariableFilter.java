/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.ci;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.febit.common.jooq.SearchForm;
import org.febit.common.jooq.annotation.*;

import org.febit.libci.platform.common.domain.ci.CiVariableKind;
import org.febit.libci.platform.common.domain.ci.CiVariableScope;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.validation.FieldLimits;
import org.febit.libci.platform.jmodel.table.TCiVariable;

import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;


@lombok.Getter
@lombok.Setter
@OrderMappingBy(CiVariableOrderMapping.class)
public class CiVariableFilter implements SearchForm {

    @Nullable
    @Hidden
    @IsNotNull(TCiVariable.Columns.DELETED_AT)
    private final Boolean isDeleted = Boolean.FALSE;

    @Nullable
    @Equals(TCiVariable.Columns.SCOPE)
    private CiVariableScope scope;

    @Nullable
    @EcmaSafeId
    @Equals(TCiVariable.Columns.PROJECT_ID)
    private Long projectId;

    @Nullable
    @Equals(TCiVariable.Columns.GIT_REPO_ID)
    @EcmaSafeId
    private Long gitRepoId;

    @Nullable
    @Size(max = FieldLimits.MAX_CI_VARIABLE_KEY_LENGTH)
    @Equals(TCiVariable.Columns.KEY)
    private String key;

    @Nullable
    @Size(max = FieldLimits.MAX_NAMESPACE_LENGTH)
    @Equals(TCiVariable.Columns.NAMESPACE)
    private String namespace;

    @Nullable
    @Equals(TCiVariable.Columns.KIND)
    private CiVariableKind kind;

    @Nullable
    @Equals(TCiVariable.Columns.PROTECTED)
    @JsonProperty("protected")
    private Boolean protected_;

    @Nullable
    @Equals(TCiVariable.Columns.MASKED)
    private Boolean masked;

    @Schema(
            description = "Ask for the plaintext; the call is denied without permission"
    )
    @Nullable
    @JsonProperty("unmasked")
    private Boolean unmasked;

    public void limitScope(CiVariableScope scope, @Nullable Long projectId, @Nullable Long gitRepoId) {
        this.scope = scope;
        this.projectId = projectId;
        this.gitRepoId = gitRepoId;
    }
}
