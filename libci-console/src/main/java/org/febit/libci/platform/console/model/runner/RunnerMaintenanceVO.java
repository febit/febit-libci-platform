/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.runner;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.jmodel.po.RunnerPO;

import org.jspecify.annotations.Nullable;

@lombok.Getter
@lombok.Setter
@JsonPropertyOrder({
        "id",
        "enabled",
        "locked",
})
public class RunnerMaintenanceVO {

    private Long id;
    private Boolean enabled;
    private Boolean locked;
    @Nullable
    private String maintenanceNote;

    public static RunnerMaintenanceVO of(RunnerPO po) {
        var vo = new RunnerMaintenanceVO();
        vo.setId(po.getId());
        vo.setEnabled(po.getEnabled());
        vo.setLocked(po.getLocked());
        vo.setMaintenanceNote(po.getMaintenanceNote());
        return vo;
    }
}
