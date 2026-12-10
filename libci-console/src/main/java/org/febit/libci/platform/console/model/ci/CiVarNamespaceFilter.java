/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.ci;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.febit.common.jooq.SearchForm;
import org.febit.common.jooq.annotation.*;

import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.validation.FieldLimits;
import org.febit.libci.platform.jmodel.table.TCiVarNamespace;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

@lombok.Getter
@lombok.Setter
@OrderMappingBy(CiVarNamespaceOrderMapping.class)
public class CiVarNamespaceFilter implements SearchForm {

    @Nullable
    @Hidden
    @IsNotNull(TCiVarNamespace.Columns.DELETED_AT)
    private final Boolean isDeleted = Boolean.FALSE;

    @NotNull
    @Equals(TCiVarNamespace.Columns.PROJECT_ID)
    @EcmaSafeId
    private Long projectId;

    @Nullable
    @Size(max = FieldLimits.MAX_NAMESPACE_LENGTH)
    @Equals(TCiVarNamespace.Columns.NAME)
    private String name;

    @Nullable
    @Size(max = 32)
    @Equals(TCiVarNamespace.Columns.TIER)
    private String tier;

    @Nullable
    @Equals(TCiVarNamespace.Columns.PROTECTED)
    @JsonProperty("protected")
    private Boolean protected_;

    @Nullable
    @Equals(TCiVarNamespace.Columns.REQUIRE_APPROVAL)
    private Boolean requireApproval;
}
