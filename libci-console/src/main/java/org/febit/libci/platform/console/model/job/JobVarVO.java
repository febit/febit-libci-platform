/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.job;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.common.domain.job.JobVar;

import io.swagger.v3.oas.annotations.media.Schema;
import org.jspecify.annotations.Nullable;

@lombok.Getter
@lombok.Setter
@JsonPropertyOrder({
        "key",
        "value",
        "masked",
        "file",
})
public class JobVarVO {

    private String key;

    @Schema(description = "Null for masked or file variables; those expose only their key and markers")
    private @Nullable String value;
    private boolean masked;
    private boolean file;

    public static JobVarVO of(JobVar jobVar) {
        var vo = new JobVarVO();
        vo.setKey(jobVar.key());
        vo.setMasked(jobVar.meta().masked());
        vo.setFile(jobVar.meta().file());
        String value = switch (jobVar) {
            case JobVar.Plain plain -> plain.value();
            case JobVar.Encrypted ignored -> null;
        };
        vo.setValue(jobVar.sensitive() ? null : value);
        return vo;
    }
}
