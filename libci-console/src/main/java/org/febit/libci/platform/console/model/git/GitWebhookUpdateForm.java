/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.git;

import org.febit.libci.platform.common.domain.ci.ProtectedRef;
import org.febit.libci.platform.common.domain.git.event.GitEventKind;
import org.febit.libci.platform.common.validation.FieldLimits;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

@Schema(
        description = "Partial update: null keeps the value; an empty array means none, an empty ref filter allows all"
)
@lombok.Getter
@lombok.Setter
public class GitWebhookUpdateForm {

    @Nullable
    @Size(max = FieldLimits.MAX_WEBHOOK_NAME_LENGTH)
    private String name;

    @Nullable
    @Valid
    private List<GitEventKind> events;

    @Nullable
    @Valid
    private List<ProtectedRef> refsInclude;

    @Nullable
    @Valid
    private List<ProtectedRef> refsExclude;

    public List<String> changedFields() {
        var fields = new ArrayList<String>(4);
        if (name != null) {
            fields.add("name");
        }
        if (events != null) {
            fields.add("events");
        }
        if (refsInclude != null) {
            fields.add("refsInclude");
        }
        if (refsExclude != null) {
            fields.add("refsExclude");
        }
        return fields;
    }
}
