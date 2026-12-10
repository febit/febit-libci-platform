/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.ci;

import org.febit.libci.platform.common.domain.ci.CiOption;
import org.febit.libci.platform.jmodel.po.CiSettingsPO;

import java.time.Instant;

@lombok.Getter
@lombok.Setter
public class CiSettingsVO {

    private Long gitRepoId;
    private Long projectId;
    private CiOption key;
    private Object value;
    private Instant createdAt;
    private Instant updatedAt;
    private String createdBy;
    private String updatedBy;

    public static CiSettingsVO of(CiSettingsPO po) {
        var vo = new CiSettingsVO();
        vo.setGitRepoId(po.getGitRepoId());
        vo.setProjectId(po.getProjectId());
        vo.setKey(po.getKey());
        vo.setValue(po.getValue());
        vo.setCreatedAt(po.getCreatedAt());
        vo.setUpdatedAt(po.getUpdatedAt());
        vo.setCreatedBy(po.getCreatedBy());
        vo.setUpdatedBy(po.getUpdatedBy());
        return vo;
    }
}
